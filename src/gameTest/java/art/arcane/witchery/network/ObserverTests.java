package art.arcane.witchery.network;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.brewing.ResizingEffect;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.event.WitcheryEventHooks;
import art.arcane.witchery.world.ScryingView;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Exercise Forge's actual PLAY_TO_CLIENT codecs and distributors without a network socket. */
@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ObserverTests {
    private static final ResourceLocation CHANNEL = ResourceLocation.fromNamespaceAndPath(Witchery.MODID, "main");

    private static final class Mailbox extends Connection {
        final List<byte[]> messages = new ArrayList<>();

        Mailbox() { super(PacketFlow.SERVERBOUND); }

        @Override public boolean isConnected() { return true; }
        @Override public void send(Packet<?> packet) { send(packet, null); }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundCustomPayloadPacket custom && CHANNEL.equals(custom.getIdentifier())) {
                FriendlyByteBuf data = custom.getData();
                try {
                    byte[] bytes = new byte[data.readableBytes()];
                    data.readBytes(bytes);
                    messages.add(bytes);
                } finally {
                    data.release();
                }
            }
        }

        FriendlyByteBuf take(int id) {
            for (var it = messages.iterator(); it.hasNext();) {
                FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.wrappedBuffer(it.next()));
                if (data.readVarInt() == id) {
                    it.remove();
                    return data;
                }
                data.release();
            }
            throw new AssertionError("Missing Witchery message " + id);
        }
    }

    private static ServerPlayer player(ServerLevel level, String name, Vec3 position, Mailbox box) {
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
        player.setPos(position);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), box, player);
        return player;
    }

    @GameTest(template = "qa_coven_arena")
    public static void rangeAndDirectMotion(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Vec3 origin = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3)));
        var near = new Mailbox();
        var far = new Mailbox();
        var viewer = player(level, "Nearby", origin.add(7.9, 0, 0), near);
        var distant = player(level, "Distant", origin.add(8.1, 0, 0), far);
        // Forge exposes only an unmodifiable playersView. Install the pair for this synchronous broadcast only.
        List<ServerPlayer> players = ObfuscationReflectionHelper.getPrivateValue(
                PlayerList.class, level.getServer().getPlayerList(), "f_11196_");
        players.add(viewer);
        players.add(distant);
        try {
            WitcheryNetwork.sendParticlesAround(level, 1, 0, origin, 1, 2, 8);
            WitcheryNetwork.sendSoundAround(level, origin, 8, "mob.ghast.fireball", 1, 1);
            near.take(1).release();
            near.take(7).release();
            test.assertTrue(far.messages.isEmpty(), "Particle or sound leaked outside its range");
            var impulse = new Vec3(-4.5, 6.25, 0.75);
            WitcheryNetwork.pushEntity(distant, impulse);
            var push = far.take(6);
            test.assertTrue(push.readVarInt() == distant.getId() && push.readDouble() == impulse.x
                    && push.readDouble() == impulse.y && push.readDouble() == impulse.z
                    && near.messages.isEmpty(), "Push was clamped or sent to a bystander");
            push.release();
        } finally {
            players.remove(viewer);
            players.remove(distant);
            viewer.discard();
            distant.discard();
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void joiningObserversReceiveStyleAndSize(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Vec3 origin = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3)));
        var inbox = new Mailbox();
        var viewer = player(level, "Observer", origin, inbox);
        var owner = player(level, "Subject", origin, new Mailbox());
        try {
            var state = WitcheryPlayerDataProvider.get(owner).orElseThrow(IllegalStateException::new);
            state.setCreatureTypeOrdinal(4);
            state.setOtherPlayerSkin("Disguise");
            float width = owner.getBbWidth();
            ResizingEffect.setScale(owner, 0.4F);
            var start = new PlayerEvent.StartTracking(viewer, owner);
            WitcheryEventHooks.onStartTracking(start);
            ResizingEffect.onStartTracking(start);
            var style = inbox.take(4);
            test.assertTrue(style.readUtf().equals("Subject"), "Style belongs to the wrong player");
            style.readVarInt();
            style.readVarInt();
            style.readBoolean();
            test.assertTrue(style.readVarInt() == 4, "Lost the creature form");
            style.readVarInt();
            test.assertTrue(style.readUtf().equals("Disguise"), "Lost the disguise");
            style.release();
            var size = inbox.take(9);
            test.assertTrue(size.readVarInt() == owner.getId() && size.readFloat() == 0.4F
                    && owner.getBbWidth() < width, "Late observer did not receive the current hitbox scale");
            size.release();
            ResizingEffect.setScale(owner, 1);
            test.assertTrue(Math.abs(owner.getBbWidth() - width) < 0.001F, "Old hitbox did not recover");
        } finally {
            viewer.discard();
            owner.discard();
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void scryingReleaseAndPlayerResync(GameTestHelper test) {
        var level = test.getLevel();
        Vec3 origin = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 3)));
        var box = new Mailbox();
        var player = player(level, "Seer", origin, box);
        var target = player(level, "ScryTarget", origin.add(1, 0, 0), new Mailbox());
        level.addNewPlayer(player);
        try {
            WitcheryEventHooks.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
            checkOwner(test, box.take(11), player);
            checkOwner(test, box.take(5), player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            test.assertTrue(ScryingView.startTaglock(player, InteractionHand.MAIN_HAND, target), "No camera");
            var open = box.take(2);
            test.assertTrue(open.readBoolean() && open.readBoolean() && open.readVarInt() == target.getId(),
                    "Camera did not attach to the intended target");
            open.release();
            player.stopUsingItem();
            ScryingView.tick(player);
            var release = box.take(2);
            test.assertTrue(!release.readBoolean() && !release.readBoolean() && release.readVarInt() == 0
                    && ScryingView.camera(player) == null, "Camera was not released");
            release.release();
            box.messages.clear();
            WitcheryEventHooks.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player, false));
            checkOwner(test, box.take(16), player);
            box.messages.clear();
            WitcheryEventHooks.onPlayerChangedDimension(new PlayerEvent.PlayerChangedDimensionEvent(
                    player, Level.NETHER, Level.OVERWORLD));
            checkOwner(test, box.take(16), player);
        } finally {
            ScryingView.close(player);
            player.discard();
            target.discard();
        }
        test.succeed();
    }

    private static void checkOwner(GameTestHelper test, FriendlyByteBuf data, ServerPlayer player) {
        test.assertTrue(data.readUUID().equals(player.getUUID()), "Player data lost the owning UUID");
        data.release();
    }
}

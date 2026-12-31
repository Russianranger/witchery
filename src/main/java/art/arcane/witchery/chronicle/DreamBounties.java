package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.DreamSpirit;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.DreamTravel;
import art.arcane.witchery.world.WitcheryDimensions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

/** A dream is one expedition, even across logout or manifestation. Never move an item out of spirit inventory. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class DreamBounties {
    private static final String KEY = "WitcheryDreamBounties";
    private DreamBounties() {}

    public enum Task {
        PILGRIMAGE("Walk 96 blocks from arrival", 1), COTTON("Gather Somnian Cotton", 1),
        WHISPER("Greet a spirit", 1), NIGHTMARE("Slay your Nightmare", 2);
        final String title;
        final int threads;
        Task(String title, int threads) { this.title = title; this.threads = threads; }
    }

    public static void begin(ServerPlayer player) {
        var data = player.getPersistentData();
        data.remove(KEY);
        var character = ExileCharacter.current(player);
        if (!character.ready() || !inDream(player)) return;
        var session = new CompoundTag();
        session.putString("Slot", character.key());
        session.putDouble("X", player.getX());
        session.putDouble("Z", player.getZ());
        data.put(KEY, session);
        player.sendSystemMessage(Component.literal("Lucid Thread • Walk 96 blocks from arrival, gather Somnian Cotton, "
                + "sneak-use a spirit empty-handed or slay your Nightmare. Wake to collect."));
    }

    private static boolean inDream(ServerPlayer player) {
        return player.level().dimension() == WitcheryDimensions.DREAM && DreamTravel.isSpiritWalking(player)
                && player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    static void explore(ServerPlayer player) {
        if (player.level().dimension() != WitcheryDimensions.DREAM || !player.getPersistentData().contains(KEY)) return;
        var session = player.getPersistentData().getCompound(KEY);
        if (session.getBoolean(Task.PILGRIMAGE.name()) || !player.onGround() || player.isPassenger()) return;
        double dx = player.getX() - session.getDouble("X"), dz = player.getZ() - session.getDouble("Z");
        if (dx * dx + dz * dz >= 96 * 96) earn(player, Task.PILGRIMAGE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void greet(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof DreamSpirit spirit && spirit.isAlive() && !spirit.hasTimedLife()
                && event.getEntity() instanceof ServerPlayer player && event.getHand() == InteractionHand.MAIN_HAND
                && player.isShiftKeyDown() && event.getItemStack().isEmpty()) earn(player, Task.WHISPER);
    }

    public static void earn(ServerPlayer player, Task task) {
        if (!inDream(player)) return;
        var session = player.getPersistentData().getCompound(KEY);
        if (session.getBoolean(task.name()) || !session.contains("Slot")
                || !session.getString("Slot").equals(ExileCharacter.current(player).key())) return;
        session.putBoolean(task.name(), true);
        player.displayClientMessage(Component.literal(task.title + " • " + count(session) + " Lucid Thread on waking"), true);
    }

    static int count(CompoundTag session) {
        int total = 0;
        for (Task task : Task.values()) if (session.getBoolean(task.name())) total += task.threads;
        return total;
    }

    public static void wake(ServerPlayer player) {
        var session = player.getPersistentData().getCompound(KEY);
        player.getPersistentData().remove(KEY);
        int amount = count(session);
        if (amount == 0 || !player.isAlive() || player.isSpectator() || player.isCreative()
                || !session.getString("Slot").equals(ExileCharacter.current(player).key())) return;
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(WitcheryItems.LUCID_THREAD.get(), amount));
        player.sendSystemMessage(Component.literal("You brought back " + amount + " Lucid Thread from the Spirit World."));
    }
}

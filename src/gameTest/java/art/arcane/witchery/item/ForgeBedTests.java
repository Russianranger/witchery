package art.arcane.witchery.item;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.registry.WitcheryItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = Witchery.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeBedTests {
    private static final ResourceLocation BED = ResourceLocation.fromNamespaceAndPath(Witchery.MODID, "qa_forge_bed");

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(net.minecraft.core.registries.Registries.BLOCK, BED, () -> new Block(BlockBehaviour.Properties.of()) {
            @Override
            public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, Entity player) {
                return true;
            }
        });
    }

    @GameTest(template = "qa_coven_arena")
    public static void propertylessForgeBedUsesExactRespawn(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        var collector = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BedReader"));
        var kit = (TaglockItem) WitcheryItems.getRequired("taglockkit").get();
        var hand = InteractionHand.MAIN_HAND;
        collector.setPos(Vec3.atBottomCenterOf(pos.north()));
        level.addNewPlayer(collector);
        try {
            collector.setItemInHand(hand, new ItemStack(kit));
            var use = new UseOnContext(collector, hand, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            test.assertFalse(kit.onItemUseFirst(collector.getMainHandItem(), use).consumesAction(), "Stone is not a bed");
            var bed = ForgeRegistries.BLOCKS.getValue(BED).defaultBlockState();
            level.setBlockAndUpdate(pos, bed);
            level.setBlockAndUpdate(pos.east(), bed);
            collector.setRespawnPosition(level.dimension(), pos.east(), 0, true, false);
            test.assertTrue(kit.onItemUseFirst(collector.getMainHandItem(), use).consumesAction()
                    && !TaglockItem.isBound(collector.getMainHandItem()), "An adjacent bed is a different target");
            collector.setRespawnPosition(level.dimension(), pos, 0, true, false);
            kit.onItemUseFirst(collector.getMainHandItem(), use);
            test.assertTrue(TaglockItem.isBoundTo(collector.getMainHandItem(), collector), "Resolve the exact Forge bed");
            collector.setItemInHand(hand, new ItemStack(kit));
            collector.setRespawnPosition(level.dimension(), null, 0, false, false);
            collector.setShiftKeyDown(true);
            kit.onItemUseFirst(collector.getMainHandItem(), use);
            test.assertTrue(TaglockItem.isBoundTo(collector.getMainHandItem(), collector), "Crouch to self-bind");
        } finally {
            collector.discard();
        }
        test.succeed();
    }
}

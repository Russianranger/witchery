package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.world.DreamTravel;
import art.arcane.witchery.world.WitcheryDimensions;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;
import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class BackpackTests {
    private static ItemStack bag(String tier) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(
                ResourceLocation.parse("sophisticatedbackpacks:" + tier + "backpack")));
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery_pack_travel", timeoutTicks = 400)
    public static void realBackpacksStayWithTheirInventory(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "BagTraveller"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(4, 2, 4))));
        var slots = CuriosApi.getCuriosInventory(player).orElseThrow(IllegalStateException::new)
                .getStacksHandler("back").orElseThrow().getStacks();
        var physical = bag("diamond_");
        var wrapper = new BackpackWrapper(physical);
        wrapper.getInventoryHandler().setStackInSlot(0, new ItemStack(Items.DIAMOND, 7));
        var id = wrapper.getContentsUuid().orElseThrow();
        try {
            for (var tier : List.of("", "copper_", "iron_", "gold_", "diamond_", "netherite_")) {
                var stack = bag(tier);
                test.assertTrue(slots.isItemValid(0, stack) && stack.is(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("witchery:dream_backpacks"))),
                        "Uncovered Curios tier " + tier);
            }
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            }
            slots.setStackInSlot(0, physical);
            DreamTravel.requestSleep(player);
            DreamTravel.processRequests(player);
            test.assertTrue(player.level().dimension().equals(WitcheryDimensions.DREAM) && slots.getStackInSlot(0).isEmpty(),
                    "A physical backpack cannot enter Dream");
            slots.setStackInSlot(0, bag("iron_"));
            DreamTravel.grantManifestation(player, 60);
            DreamTravel.requestManifest(player);
            DreamTravel.processRequests(player);
            test.assertTrue(DreamTravel.isGhost(player) && slots.getStackInSlot(0).isEmpty(), "Ghost has no Dream bag");
            slots.setStackInSlot(0, bag("gold_"));
            DreamTravel.requestReturnFromGhost(player);
            DreamTravel.processRequests(player);
            test.assertTrue(!DreamTravel.isGhost(player) && slots.getStackInSlot(0).is(bag("iron_").getItem()),
                    "Return from manifestation restores the Dream bag");
            DreamTravel.requestWake(player);
            DreamTravel.processRequests(player);
            var restored = new BackpackWrapper(slots.getStackInSlot(0));
            var contents = restored.getInventoryHandler().getStackInSlot(0);
            test.assertTrue(restored.getContentsUuid().orElseThrow().equals(id)
                    && contents.is(Items.DIAMOND) && contents.getCount() == 7, "Keep the physical bag and contents");
            test.assertTrue(player.getInventory().getFreeSlot() < 0
                    && player.getInventory().countItem(bag("gold_").getItem()) == 0,
                    "A ghost pickup must not overwrite a full inventory");
            // Emulate the player's persisted data being read again, with space freed for recovery.
            var persisted = player.getPersistentData();
            var key = net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
            persisted.put(key, persisted.getCompound(key).copy());
            player.getInventory().setItem(2, ItemStack.EMPTY);
            DreamTravel.recoverPendingInventory(player);
            DreamTravel.recoverPendingInventory(player);
            test.assertTrue(player.getInventory().countItem(bag("gold_").getItem()) == 1
                    && player.getInventory().countItem(physical.getItem()) == 0
                    && player.getInventory().countItem(bag("iron_").getItem()) == 0,
                    "Occupied slot fallback returns the ghost pickup once, never the parked Dream bag");
        } finally {
            if (DreamTravel.isSpiritWalking(player)) {
                DreamTravel.requestWake(player);
                DreamTravel.processRequests(player);
            }
            player.discard();
        }
        test.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.brewing.BrewMixture;
import art.arcane.witchery.entity.SymbolProjectile;
import art.arcane.witchery.item.LeonardsUrnItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.item.BroomItem;
import art.arcane.witchery.item.MysticBranchItem;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.workshop.Commission.Trade;
import art.arcane.witchery.workshop.Fitting;
import art.arcane.witchery.workshop.Fitting.Tool;
import art.arcane.witchery.workshop.WorkshopMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.function.Consumer;

import static art.arcane.witchery.workshop.Fitting.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class WorkshopTests {
    private static final String ROOM = "qa_coven_arena";
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static WorkshopMenu bench(ServerPlayer player, Tool tool) {
        var pos = player.blockPosition().east();
        player.level().setBlockAndUpdate(pos, tool.station().defaultBlockState());
        var menu = new WorkshopMenu(42, player.getInventory(), tool, ContainerLevelAccess.create(player.level(), pos));
        var equipment = new ItemStack(WitcheryItems.getRequired(tool == Tool.BROOM ? "enchanted_broom" : "mysticbranch").get());
        equipment.setHoverName(Component.literal("Oriole"));
        menu.getSlot(0).set(equipment);
        return menu;
    }

    private static ItemStack supply(String id) {
        return new ItemStack(WitcheryItems.WORKSHOP.get(id).get());
    }

    private static void apply(GameTestHelper t, WorkshopMenu menu, ServerPlayer player, String id) {
        menu.getSlot(1).set(supply(id));
        t.assertTrue(menu.clickMenuButton(player, 0), "Could not fit " + id);
    }

    private static ItemStack build(GameTestHelper t, ServerPlayer player, Fitting first, Fitting second, Fitting third) {
        var menu = bench(player, first.socket.tool);
        for (var name : new String[]{first.id, "twine_binding", second.id, "prism_setting", third.id}) apply(t, menu, player, name);
        return menu.equipment().copy();
    }

    @GameTest(template = ROOM)
    public static void sharedTwineMountRefundsBothWays(GameTestHelper t) {
        var player=PerkTests.reader(t).player;
        var menu=bench(player,Tool.WAND);
        apply(t,menu,player,"twine_binding");
        apply(t,menu,player,"pallbearer_tip");
        apply(t,menu,player,"gravebell_core");
        t.assertTrue(menu.input().is(PALLBEARER_TIP.item()) && PALLBEARER_TIP.socket.on(menu.equipment())==null,"Refund tip");
        apply(t,menu,player,"pallbearer_tip");
        t.assertTrue(menu.input().is(GRAVEBELL_CORE.item()) && GRAVEBELL_CORE.socket.on(menu.equipment())==null,"Refund core");
        apply(t,menu,player,"prism_setting");
        apply(t,menu,player,"gravebell_core");
        t.assertTrue(menu.input().isEmpty() && PALLBEARER_TIP.socket.on(menu.equipment())==PALLBEARER_TIP
                && GRAVEBELL_CORE.socket.on(menu.equipment())==GRAVEBELL_CORE,"Prism preserves both");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void completeWorkshopCatalog(GameTestHelper t) {
        var level = t.getLevel();
        var player = PerkTests.reader(t).player;
        for (var tool : Tool.values()) {
            var menu = bench(player, tool);
            for (int row = 0; row < 3; row++) {
                if (row > 0) apply(t, menu, player, row == 1 ? "twine_binding" : "prism_setting");
                int choices = 0;
                for (var part : Fitting.values()) {
                    if (part.socket != tool.socket(row)) continue;
                    choices++;
                    apply(t, menu, player, part.id);
                    var saved = ItemStack.of(menu.equipment().save(new CompoundTag()));
                    t.assertTrue(part.socket.on(saved) == part && saved.getHoverName().getString().equals("Oriole"), "Fit and persist " + part);
                    t.assertTrue(menu.clickMenuButton(player, row + 1) && menu.input().is(part.item())
                            && !menu.clickMenuButton(player, row + 1), "Return " + part + " once");
                    menu.getSlot(1).set(ItemStack.EMPTY);
                }
                t.assertTrue(choices == switch (tool.socket(row)) { case CORE -> 11; case TIP -> 18; default -> 4; }, "All alternatives per socket");
            }
        }
        for (var entry : WitcheryItems.WORKSHOP.entrySet()) {
            boolean material = false;
            for (Trade trade : Trade.values()) if (entry.getValue().get() == trade.material()) material = true;
            if (material) continue;
            var recipe = level.getRecipeManager().byKey(ResourceLocation.parse("witchery:" + entry.getKey())).orElseThrow();
            t.assertTrue(recipe.getResultItem(level.registryAccess()).is(entry.getValue().get()), "Missing recipe " + entry.getKey());
        }
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void benchRefusesForgedAndDistantOperations(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var menu = bench(player, Tool.BROOM);
        for (var id : new String[]{"rime_tip", "swift_grip", "otter_brush", "prism_setting", "thorn_silk"}) {
            menu.getSlot(1).set(supply(id));
            t.assertTrue(!menu.clickMenuButton(player, 0) && menu.input().getCount() == 1, "Blocked " + id);
        }
        menu.getSlot(1).set(ItemStack.EMPTY);
        player.getInventory().setItem(9, new ItemStack(GALE_SHAFT.item(), 8));
        menu.quickMoveStack(player, 2);
        t.assertTrue(menu.input().getCount() == 1 && player.getInventory().getItem(9).getCount() == 7, "Move one part");
        t.assertTrue(menu.clickMenuButton(player, 0) && !menu.clickMenuButton(player, 0), "No double application");
        apply(t, menu, player, HARE_SHAFT.id);
        t.assertTrue(menu.input().is(GALE_SHAFT.item()) && HARE_SHAFT.socket.on(menu.equipment()) == HARE_SHAFT,
                "Return old part on swap");
        t.assertTrue(!menu.clickMenuButton(player, -1) && !menu.clickMenuButton(player, 4)
                && !menu.clickMenuButton(player, 1), "No bad indices or removing onto the old part");
        var pos = player.blockPosition();
        player.setPos(player.position().add(25, 0, 0));
        t.assertTrue(!menu.clickMenuButton(player, 0), "No distant edits");
        player.setPos(Vec3.atBottomCenterOf(pos));
        t.getLevel().setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
        t.assertTrue(!menu.clickMenuButton(player, 0), "Broken table invalidates session");
        menu.removed(player);
        t.assertTrue(player.getInventory().countItem(GALE_SHAFT.item()) == 8 && player.getInventory().countItem(
                WitcheryItems.getRequired("enchanted_broom").get()) == 1, "Closing returns gear and loose part");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void flightPartsSurviveParkingAndChangeHandling(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var stack = build(t, player, HARE_SHAFT, ANCHOR_BRUSH, DOWN_CHARM);
        var level = t.getLevel();
        var broom = WitcheryEntities.BROOM.get().create(level);
        broom.equip(stack);
        broom.setBrushColor(13);
        broom.setCustomName(stack.getHoverName());
        var reloaded = WitcheryEntities.BROOM.get().create(level);
        reloaded.load(broom.saveWithoutId(new CompoundTag()));
        var origin = player.position().add(0, 40, 0);
        reloaded.setPos(origin);
        player.setYRot(0);
        player.setXRot(0);
        player.zza = 1;
        t.assertTrue(player.startRiding(reloaded, true), "Mount restored broom");
        reloaded.tick();
        t.assertTrue(Math.abs(reloaded.getZ() - origin.z - 0.01225) < 0.00001, "Hare takeoff thrust");
        player.zza = 0;
        reloaded.setDeltaMovement(0.2, 0.25, 0);
        reloaded.tick();
        t.assertTrue(Math.abs(reloaded.getDeltaMovement().x - 0.1089) < 0.0001 && reloaded.getDeltaMovement().y == 0, "Anchor hover");
        player.stopRiding();
        t.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "Down charm");
        player.setShiftKeyDown(true);
        reloaded.interact(player, HAND);
        var result = player.getMainHandItem();
        t.assertTrue(reloaded.isRemoved() && HARE_SHAFT.socket.on(result) == HARE_SHAFT && BroomItem.brushColor(result) == 13
                && result.getHoverName().getString().equals("Oriole"), "Dye, name and fittings returned");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void branchReadsActualGripInOffhand(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var menu = bench(player, Tool.WAND);
        var grips = new Fitting[]{SWIFT_GRIP, STEADY_GRIP, COMPASS_GRIP, MIRROR_GRIP};
        var expected = new String[]{"→", "", "→", "←"};
        for (int i = 0; i < grips.length; i++) {
            apply(t, menu, player, grips[i].id);
            var stack = menu.equipment().copy();
            player.setItemInHand(InteractionHand.OFF_HAND, stack);
            player.setXRot(0);
            player.setYRot(0);
            stack.use(t.getLevel(), player, InteractionHand.OFF_HAND);
            player.setXRot(i == 2 ? -8 : 0);
            player.setYRot(i == 0 ? 5 : 10);
            stack.getItem().onUseTick(t.getLevel(), player, stack, 35999);
            t.assertTrue(MysticBranchItem.strokes(player).equals(expected[i]), "Gesture using " + grips[i]);
            player.stopUsingItem();
        }
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void branchCostsAndTipsSurviveDreamerRefunds(GameTestHelper t) {
        var book = PerkTests.reader(t);
        var player = book.player;
        book.add(ChronicleRules.Deed.DREAM);
        PerkTests.specialize(book, ChronicleRules.Path.DREAMER, 1, 6);
        var fast = build(t, player, SWIFT_GRIP, COMET_CORE, TRACKER_TIP);
        var slow = build(t, player, STEADY_GRIP, STILLWATER_CORE, RIME_TIP);
        var charges = new ArrayList<CompoundTag>();
        Consumer<EntityJoinLevelEvent> capture = event -> {
            if (event.getEntity() instanceof SymbolProjectile bolt && bolt.getOwner() == player)
                charges.add(bolt.saveWithoutId(new CompoundTag()));
        };
        MinecraftForge.EVENT_BUS.addListener(capture);
        try {
            player.setYRot(0);
            player.setXRot(0);
            InfusionEnergy.grant(player, InfernalInfusion.ID, 5);
            SymbolSpell.STUPEFY.cast(t.getLevel(), player, 1, fast);
            t.assertTrue(charges.isEmpty(), "Must pay full tuned cost up front");
            InfusionEnergy.grant(player, InfernalInfusion.ID, 20);
            SymbolSpell.STUPEFY.cast(t.getLevel(), player, 1, fast);
            SymbolSpell.STUPEFY.cast(t.getLevel(), player, 1, slow);
            var energy = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            t.assertTrue(energy.getInt("witcheryInfusionCharges") == 15 && book.data.getInt("wandQuarters") == 0,
                    "Six and four spent, half of each refunded");
            t.assertTrue(charges.size() == 2 && charges.get(0).getString("WorkshopTip").equals("tracker_tip")
                    && charges.get(1).getString("WorkshopTip").equals("rime_tip")
                    && Math.abs(charges.get(0).getFloat("AccelerationZ") - 0.42) < 0.0001
                    && Math.abs(charges.get(1).getFloat("AccelerationZ") - 0.225) < 0.0001, "Independent bolt trajectories");
            SymbolSpell.CRUCIO.cast(t.getLevel(), player, 1, fast);
            t.assertTrue(charges.size() == 3 && !charges.get(2).contains("WorkshopTip")
                    && Math.abs(charges.get(2).getFloat("AccelerationZ") - 0.3) < 0.0001, "Curse keeps original launch rules");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(capture);
        }
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void supportCoresPreserveIngredientsAndFood(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var balm = build(t, player, STEADY_GRIP, BALM_CORE, WARDEN_TIP);
        var distiller = build(t, player, COMPASS_GRIP, ALEMBIC_CORE, LODESTONE_TIP);
        InfusionEnergy.grant(player, InfernalInfusion.ID, 200);
        player.setHealth(8);
        player.getFoodData().setFoodLevel(20);
        SymbolSpell.EPISKEY.cast(t.getLevel(), player, 1, balm);
        t.assertTrue(player.getFoodData().getFoodLevel() == 17 && !player.hasEffect(MobEffects.CONFUSION),
                "Balm pays three hunger and avoids new nausea");
        var ingredients = java.util.List.of(new ItemStack(Items.NETHER_WART), new ItemStack(Items.GUNPOWDER),
                new ItemStack(WitcheryIngredient.WEB.item()));
        var brew = BrewMixture.from(ingredients);
        var bottle = new ItemStack(WitcheryItems.getRequired("brewbottle").get());
        bottle.setTag(brew.bottleTag(ingredients));
        var urn = new ItemStack(WitcheryItems.getRequired("leonardsurn").get());
        LeonardsUrnItem.saveContents(urn, java.util.List.of(bottle));
        player.getInventory().setItem(1, urn);
        SymbolSpell.LEONARD_1.cast(t.getLevel(), player, 1, distiller);
        int raw = Math.max(4, brew.used() * 2);
        int expected = 199 - Math.max(4, raw - raw / 3);
        t.assertTrue(ItemStack.matches(LeonardsUrnItem.contents(urn).get(0), bottle)
                && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt("witcheryInfusionCharges") == expected,
                "Alembic pays the discounted cost, retaining the original bottle");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void broomPilotsChooseBetweenCruiseClimbAndControl(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var level = t.getLevel();
        var cruise = build(t, player, GALE_SHAFT, OTTER_BRUSH, OWLSIGHT_CHARM);
        var climb = build(t, player, SUMMIT_SHAFT, CRAB_BRUSH, GLEANER_CHARM);
        var dive = build(t, player, SWALLOW_SHAFT, KESTREL_BRUSH, SENTINEL_CHARM);
        var base = t.absolutePos(new BlockPos(5, 190, 5));
        for (var pos : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, 3, 6)))
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        var origin = Vec3.atBottomCenterOf(base);
        var broom = WitcheryEntities.BROOM.get().create(level);
        broom.setPos(origin);
        player.setYRot(0);
        player.setXRot(0);
        player.zza = 1;
        t.assertTrue(player.startRiding(broom, true), "Test pilot");
        broom.equip(cruise);
        broom.setDeltaMovement(0, 0, 2);
        broom.tick();
        t.assertTrue(Math.abs(broom.getZ() - origin.z - 1.125) < 1e-6, "Gale speed cap, displacement " + broom.position().subtract(origin) + ", velocity " + broom.getDeltaMovement());
        var surface = broom.blockPosition().below();
        level.setBlockAndUpdate(surface, Blocks.WATER.defaultBlockState());
        player.setXRot(60);
        double start = broom.getZ();
        broom.setDeltaMovement(0, 0, 2);
        broom.tick();
        t.assertTrue(Math.abs(broom.getZ() - start - 1.35) < 1e-6 && broom.getDeltaMovement().y == 0, "Otter skimming " + broom.getDeltaMovement());
        level.setBlockAndUpdate(surface, Blocks.AIR.defaultBlockState());
        broom.equip(climb);
        player.setXRot(-90);
        player.xxa = 1;
        broom.setDeltaMovement(Vec3.ZERO);
        broom.tick();
        t.assertTrue(broom.getDeltaMovement().y > 0.2 && broom.getDeltaMovement().x > 0.04, "Summit climb and lateral strafe");
        broom.equip(dive);
        player.xxa = 0;
        player.setXRot(0);
        broom.setDeltaMovement(0.5, 0, 0);
        broom.tick();
        t.assertTrue(Math.abs(broom.getDeltaMovement().x - 0.3762) < 1e-5, "Swallow turn");
        player.zza = -1;
        broom.tick();
        t.assertTrue(broom.getDeltaMovement().y < -0.41, "Kestrel dive");
        player.stopRiding();
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void commissionsPauseResumeAndPayOnlyOnce(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        var other = PerkTests.reader(t).player;
        var worker = WitcheryEntities.GOBLIN.get().create(t.getLevel());
        worker.setPos(player.position());
        player.setShiftKeyDown(true);
        other.setShiftKeyDown(true);
        var order = new ItemStack(Trade.SMITH.supply(), 5);
        player.setItemInHand(HAND, order);
        worker.orders.interact(worker, player, HAND);
        t.assertTrue(order.getCount() == 5 && !worker.orders.busy(), "Cannot order from a free worker");
        worker.setLeashedTo(player, false);
        for (int i = 0; i < 5; i++) worker.orders.interact(worker, player, HAND);
        t.assertTrue(order.getCount() == 1 && worker.orders.busy(), "Consume four at most");
        for (int i = 0; i < 200; i++) worker.orders.tick(worker);
        var saved = worker.saveWithoutId(new CompoundTag());
        var loaded = WitcheryEntities.GOBLIN.get().create(t.getLevel());
        loaded.load(saved);
        loaded.dropLeash(false, false);
        for (int i = 0; i < 400; i++) loaded.orders.tick(loaded);
        t.assertTrue(loaded.orders.experience(Trade.SMITH) == 0, "Cannot progress while unleashed");
        loaded.setLeashedTo(player, false);
        for (int i = 0; i < 200; i++) loaded.orders.tick(loaded);
        t.assertTrue(loaded.orders.experience(Trade.SMITH) == 1, "Partial progress restored");
        loaded.orders.interact(loaded, other, HAND);
        t.assertTrue(other.getInventory().countItem(Trade.SMITH.material()) == 0, "No theft");
        player.setItemInHand(HAND, new ItemStack(Items.SHEARS));
        loaded.orders.interact(loaded, player, HAND);
        loaded.orders.interact(loaded, player, HAND);
        t.assertTrue(player.getInventory().countItem(Trade.SMITH.material()) == 2
                && player.getInventory().countItem(Trade.SMITH.supply()) == 3
                && player.getInventory().countItem(Items.IRON_NUGGET) == 1 && !loaded.orders.busy(),
                "Cancellation returns only outstanding bundles plus completed goods once");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void workersTrainEachTradeSeparately(GameTestHelper t) {
        var player = PerkTests.reader(t).player;
        player.setShiftKeyDown(true);
        var worker = WitcheryEntities.GOBLIN.get().create(t.getLevel());
        worker.setLeashedTo(player, false);
        for (var job : Trade.values()) {
            t.assertTrue(worker.orders.experience(job) == 0, "Training is local to a craft");
            for (int i = 0; i < 13; i++) {
                // Leave hotbar slot zero clear for collection.
                player.getInventory().selected = 0;
                player.setItemInHand(HAND, new ItemStack(job.supply()));
                worker.orders.interact(worker, player, HAND);
                int duration = i < 4 ? 400 : i < 12 ? 300 : 200;
                for (int tick = 1; tick < duration; tick++) worker.orders.tick(worker);
                t.assertTrue(worker.orders.busy(), "No early completion");
                worker.orders.tick(worker);
                t.assertTrue(!worker.orders.busy(), "Correct training speed");
                worker.orders.interact(worker, player, HAND);
                t.assertTrue(player.getInventory().countItem(job.material()) == (i + 1) * 2 + (i == 12 ? 1 : 0),
                        "Yield for " + job + " order " + (i + 1));
                if (!player.getMainHandItem().isEmpty()) {
                    var collected = player.getInventory().removeItemNoUpdate(0);
                    player.getInventory().setItem(10 + job.ordinal(), collected);
                }
            }
        }
        t.succeed();
    }
}

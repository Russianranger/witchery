package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.block.entity.CrystalBallBlockEntity;
import art.arcane.witchery.brewing.BrewMixture;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.item.LeonardsUrnItem;
import art.arcane.witchery.menu.LeonardsUrnMenu;
import art.arcane.witchery.prediction.Predictions;
import art.arcane.witchery.registry.WitcheryBlocks;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static art.arcane.witchery.chronicle.Ledger.Section.GLASS;
import static art.arcane.witchery.registry.WitcheryEffects.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class GlassTests {
    private static final String ROOM = "qa_coven_arena";

    private static CrystalBallBlockEntity focus(Chronicle b) {
        var p = b.player;
        var level = p.serverLevel();
        var pos = p.blockPosition().east(2);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, WitcheryBlocks.getRequired("crystalball").get().defaultBlockState());
        Predictions.attune(p);
        Divination.open(p, pos);
        var ball = Divination.focus(b);
        ball.readAt(level.getGameTime() - 101);
        return ball;
    }

    private static ItemStack splash(Item item) {
        var ingredients = List.of(new ItemStack(Items.NETHER_WART), new ItemStack(Items.GUNPOWDER), new ItemStack(item));
        var stack = new ItemStack(WitcheryItems.getRequired("brewbottle").get());
        stack.setTag(BrewMixture.from(ingredients).bottleTag(ingredients));
        return stack;
    }

    private static ItemStack urn(Item reagent) {
        var urn = new ItemStack(WitcheryItems.getRequired("leonardsurn").get());
        LeonardsUrnItem.saveContents(urn, List.of(splash(reagent)));
        return urn;
    }

    @GameTest(template = ROOM)
    public static void pairedCauldronBrewsSurviveBottling(GameTestHelper t) {
        var book = PerkTests.reader(t);
        var reagents = List.of(Items.AMETHYST_SHARD, Items.HONEYCOMB, Items.PACKED_ICE);
        var effects = List.of(SEERS_EYE, GLOAMING, WAX_SEAL, SOUL_CHOIR, RIMEGLASS, ASH_MANTLE);
        for (int i = 0; i < effects.size(); i++) {
            var recipe = new ArrayList<ItemStack>();
            recipe.add(new ItemStack(Items.NETHER_WART));
            if (i % 2 == 1) recipe.add(new ItemStack(Items.FERMENTED_SPIDER_EYE));
            var ingredient = new ItemStack(reagents.get(i / 2));
            t.assertTrue(BrewMixture.canAdd(recipe, ingredient), "Legal cauldron addition " + i);
            recipe.add(ingredient);
            var mixture = BrewMixture.from(recipe);
            var reloaded = BrewMixture.from(mixture.bottleTag(recipe));
            t.assertTrue(reloaded.used() == 2 && reloaded.effects().size() == 1
                    && reloaded.effects().get(0).effect() == effects.get(i).get(), "Correct inversion " + i);
            reloaded.drink(book.player);
            t.assertTrue(book.player.hasEffect(effects.get(i).get()), "Drink effect " + i);
        }
        t.assertTrue(book.data.getBoolean("goal_drinkGlass"), "First drink tracked");
        t.assertTrue(OracleBrew.intercept(book.player) && !OracleBrew.intercept(book.player), "One seal per hit");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "reading_cost")
    public static void wovenOmenDoesNotOverwritePendingReadings(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var ball = focus(b);
        var altar = ExpeditionTests.altar(t.getLevel(), p.blockPosition().offset(-2, 0, -3));
        b.data.putBoolean("lesson_SIGHT", true);
        p.getInventory().add(new ItemStack(WitcheryItems.LUCID_THREAD.get(), 2));
        new Ledger(b, GLASS).execute("weaveIRON");
        String forecast = Predictions.forecast(p);
        t.assertTrue(!Predictions.clear(p) && altar.power() == 4500 && !ball.ready(t.getLevel().getGameTime()),
                "A reading uses altar, thread and cooldown");
        b.data.remove("weaveAfter");
        ball.readAt(t.getLevel().getGameTime() - 101);
        new Ledger(b, GLASS).execute("weaveOWL");
        t.assertTrue(!Predictions.weave(p, Predictions.Fortune.OWL) && forecast.equals(Predictions.forecast(p))
                && p.getInventory().countItem(WitcheryItems.LUCID_THREAD.get()) == 1 && altar.power() == 4500,
                "Player forecast survives character changes and stale requests");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "reading_guard")
    public static void focusChecksRedstoneRangeSuppliesAndRemoval(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var ball = focus(b);
        var pos = ball.getBlockPos();
        var altar = ExpeditionTests.altar(t.getLevel(), p.blockPosition().offset(-2, 0, -3));
        b.data.putBoolean("lesson_WAX", true);
        new Ledger(b, GLASS).execute("pressWax");
        p.getInventory().add(new ItemStack(Items.HONEYCOMB, 2));
        var pending = new Ledger(b, GLASS);
        t.getLevel().setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        pending.execute("pressWax");
        t.assertTrue(Divination.focus(b) == null, "Redstone blocks magic");
        t.getLevel().setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
        var start = p.position();
        p.setPos(start.add(15,0,0));
        new Ledger(b, GLASS).execute("pressWax");
        p.setPos(start);
        t.assertTrue(altar.power() == 5000 && p.getInventory().countItem(Items.HONEYCOMB) == 2, "No failed payment");
        new Ledger(b, GLASS).execute("pressWax");
        t.assertTrue(p.hasEffect(WAX_SEAL.get()) && altar.power() == 4750, "One charge paid");
        t.getLevel().removeBlock(pos, false);
        t.assertTrue(Divination.focus(b) == null, "Removed focus");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void guestLessonsCheckOwnerCharacterAndOffering(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var guest = WitcheryEntities.BABA_YAGA.get().create(t.getLevel());
        guest.setPos(b.player.position());
        var offering = new ItemStack(Items.AMETHYST_SHARD, 3);
        guest.invite(b.player, "wrong");
        t.assertFalse(Divination.teach(b.player, guest, offering), "Wrong profile");
        guest.invite(b.player, b.character.key());
        var saved = new CompoundTag();
        guest.addAdditionalSaveData(saved);
        var reload = WitcheryEntities.BABA_YAGA.get().create(t.getLevel());
        reload.readAdditionalSaveData(saved);
        reload.setPos(b.player.position());
        t.assertFalse(Divination.teach(PerkTests.reader(t).player, reload, offering), "Wrong owner");
        Divination.teach(b.player, reload, offering);
        Divination.teach(b.player, reload, offering);
        var other = Chronicle.open(b.player, new ExileCharacter("other", 80, true), true);
        t.assertTrue(offering.getCount() == 2 && Divination.Lesson.SIGHT.learned(b)
                && !Divination.Lesson.SIGHT.learned(other), "One permanent lesson in original slot");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "glass_guest")
    public static void invitationsRespectSpaceAndCooldown(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        for (var dir : Direction.Plane.HORIZONTAL) {
            var feet = p.blockPosition().relative(dir, 2);
            for (int y = -1; y <= 2; y++) t.getLevel().setBlockAndUpdate(feet.above(y), Blocks.STONE.defaultBlockState());
        }
        t.assertFalse(Divination.invite(b), "No room");
        t.assertTrue(b.remaining("inviteAfter") == 0, "No wait for failed visit");
        var free = p.blockPosition().north(2);
        for (int y = 0; y <= 2; y++) t.getLevel().setBlockAndUpdate(free.above(y), Blocks.AIR.defaultBlockState());
        t.assertTrue(Divination.invite(b) && !Divination.invite(b), "One guest at a time");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void rimeglassBreaksAnActiveShieldForSixSeconds(GameTestHelper t) {
        var level = t.getLevel();
        var boss = WitcheryEntities.LEONARD.get().create(level);
        var caster = PerkTests.reader(t).player;
        boss.setPos(caster.position());
        var phase = new CompoundTag();
        phase.putBoolean("Shielded", true);
        phase.putInt("Tithe", 50);
        boss.readAdditionalSaveData(phase);
        var brew = LeonardsUrnItem.splash(splash(Items.PACKED_ICE));
        t.assertTrue(brew != null, "Packed ice makes an urn-compatible splash");
        brew.applySplash(boss, caster, caster, 1, false);
        t.assertTrue(boss.hasEffect(RIMEGLASS.get()), "The shield admits a Rimeglass splash");
        boss.aiStep();
        var state = new CompoundTag();
        boss.addAdditionalSaveData(state);
        t.assertTrue(!state.getBoolean("Shielded") && state.getInt("SoulBreak") == 120
                && !boss.hasEffect(RIMEGLASS.get()), "Consume the brew once and expose Leonard");
        var next = WitcheryEntities.LEONARD.get().create(level);
        next.readAdditionalSaveData(state);
        next.aiStep();
        next.addAdditionalSaveData(state);
        t.assertTrue(state.getInt("SoulBreak") == 119, "Rejoining does not restart shield break");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void ashAndGloamingProtectOnlyUnderTheirConditions(GameTestHelper t) {
        var p = PerkTests.reader(t).player;
        ASH_MANTLE.get().applyEffectTick(p, 0);
        t.assertFalse(p.hasEffect(MobEffects.FIRE_RESISTANCE), "No permanent fire immunity");
        p.setSecondsOnFire(3);
        ASH_MANTLE.get().applyEffectTick(p, 0);
        t.assertTrue(!p.isOnFire() && p.hasEffect(MobEffects.FIRE_RESISTANCE) && p.hasEffect(MobEffects.MOVEMENT_SPEED),
                "Only burning triggers an escape");
        var husk = net.minecraft.world.entity.EntityType.HUSK.create(t.getLevel());
        husk.setPos(p.position().add(1, 0, 0));
        t.getLevel().addFreshEntity(husk);
        try {
            husk.setTarget(p);
            GLOAMING.get().applyEffectTick(p, 0);
            t.assertTrue(husk.getTarget() == p, "Standing retains aggro");
            p.setShiftKeyDown(true);
            GLOAMING.get().applyEffectTick(p, 0);
            t.assertTrue(husk.getTarget() == null, "Crouching still breaks pursuit");
        } finally {
            husk.discard();
        }
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void wellSelectionBelongsToTheLockedUrn(GameTestHelper t) {
        var p = PerkTests.reader(t).player;
        var a = urn(Items.PACKED_ICE);
        var b = urn(Items.HONEYCOMB);
        var joined = LeonardsUrnItem.upgrade(a, b);
        p.setItemInHand(InteractionHand.MAIN_HAND, joined);
        var menu = new LeonardsUrnMenu(1, p.getInventory(), joined, p.getInventory().selected);
        t.assertTrue(!menu.clickMenuButton(p, 2) && menu.clickMenuButton(p, 1)
                && LeonardsUrnItem.selected(joined.copy()) == 1, "Only unlocked wells are selectable");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.getInventory().setItem(1, a);
        p.setItemInHand(InteractionHand.OFF_HAND, joined);
        t.assertTrue(!menu.clickMenuButton(p, 0) && ItemStack.matches(LeonardsUrnItem.readSpell(p, 1), splash(Items.HONEYCOMB)),
                "The offhand wins over a spare. A stale menu cannot write.");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void quickCastAndGesturesSpendTheSameInfusion(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var urn = urn(Items.AMETHYST_SHARD);
        var branch = new ItemStack(WitcheryItems.getRequired("mysticbranch").get());
        InfusionEnergy.grant(p, InfernalInfusion.ID, 50);
        p.setItemInHand(InteractionHand.MAIN_HAND, urn);
        p.setItemInHand(InteractionHand.OFF_HAND, branch);
        p.setShiftKeyDown(true);
        urn.use(p.level(), p, InteractionHand.MAIN_HAND);
        SymbolSpell.LEONARD_1.cast(t.getLevel(), p, 1, branch);
        SymbolSpell.LEONARD_2.cast(t.getLevel(), p, 1, branch);
        t.assertTrue(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt("witcheryInfusionCharges") == 42
                && ItemStack.matches(LeonardsUrnItem.contents(urn).get(0), splash(Items.AMETHYST_SHARD))
                && b.data.getBoolean("goal_urnShot"), "Two casts paid. The empty well is free and the brew remains.");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void urnCadenceAndKindredUseDistinctWells(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putString("urnArt", "CADENCE");
        t.assertTrue(UrnArts.chosen(b) == UrnArts.Art.PLAIN, "No art via an unlearned name");
        b.data.putBoolean("lesson_RIME", true);
        UrnArts.prepare(p, 0, 12).paid(p);
        t.assertTrue(UrnArts.prepare(p, 0, 12).cost() == 12 && UrnArts.prepare(p, 1, 12).cost() == 9, "Alternate discount");
        b.data.putLong("urnBeat", b.clock());
        t.assertTrue(UrnArts.prepare(p, 1, 12).cost() == 12, "Window expired");
        b.data.putBoolean("urnPact", true);
        b.data.putString("urnArt", "KINDRED");
        // Allow the RPG mod's initial health and spawn protection to settle before taking damage.
        var level = t.getLevel();
        level.setBlockAndUpdate(p.blockPosition().below(), Blocks.STONE.defaultBlockState());
        level.addNewPlayer(p);
        t.startSequence().thenIdle(45).thenExecute(() -> {
            try {
                p.setHealth(4);
                float start = p.getHealth();
                UrnArts.prepare(p, 1, 4).paid(p);
                t.assertTrue(!b.data.getBoolean("goal_urnChorus") && p.getHealth() == start, "No solo heal");
                UrnArts.prepare(p, 0, 4).paid(p);
                float healed = p.getHealth();
                t.assertTrue(b.data.getBoolean("goal_urnChorus") && b.remaining("urnHeal") == 12, "One paid pair");
                t.assertTrue(Math.abs(healed - start - 3) < .001F,
                        "Expected three health, saw " + start + " to " + healed + " of " + p.getMaxHealth());
                UrnArts.prepare(p, 1, 4).paid(p);
                t.assertTrue(p.getHealth() == healed, "The cooldown blocks another heal");
            } finally {
                level.removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }

    @GameTest(template = ROOM)
    public static void furnitureTurnsAndHeadChangesPreserveTheTower(GameTestHelper t) {
        for (var kind : EstateStation.Kind.values()) {
            var state = kind.block().defaultBlockState();
            t.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(HorizontalDirectionalBlock.FACING)
                    == Direction.WEST, "Station turns " + kind);
        }
        var b = PerkTests.reader(t);
        var pos = b.player.blockPosition().west();
        var level = t.getLevel();
        level.setBlockAndUpdate(pos, WitcheryBlocks.GRAVEWATCH.get().defaultBlockState());
        var tower = (Gravewatch)level.getBlockEntity(pos);
        tower.assign(b.player);
        var saved = tower.saveWithoutMetadata();
        saved.putInt("Tier", 3);
        tower.load(saved);
        b.player.setShiftKeyDown(true);
        for (var head : Ward.values()) {
            tower.inspect(b.player, new ItemStack(head.catalyst));
            t.assertTrue(level.getBlockEntity(pos) == tower && tower.tier() == 3
                    && level.getBlockState(pos).getValue(GravewatchBlock.HEAD) == head.ordinal(), "Visual head " + head);
        }
        t.succeed();
    }
    @GameTest(template = ROOM, batch = "glass_pact")
    public static void kindredRequiresARealChamberTwoWellsAndAllLessons(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        focus(b);
        b.data.putInt("circleRank", 3);
        for (var kind : List.of(EstateStation.Kind.COVENANT_HEARTH, EstateStation.Kind.BINDING_CHAMBER)) {
            var at = p.blockPosition().west(kind == EstateStation.Kind.COVENANT_HEARTH ? 1 : 2);
            t.getLevel().setBlockAndUpdate(at, kind.block().defaultBlockState());
            Homestead.link(b, kind, at);
        }
        var basic = urn(Items.HONEYCOMB);
        p.getInventory().setItem(2, basic);
        var heart = art.arcane.witchery.item.WitcheryIngredient.DEMON_HEART.item();
        p.getInventory().add(new ItemStack(heart, 2));
        for (var lesson : Divination.Lesson.values()) b.data.putBoolean(lesson.key(), true);
        new Ledger(b, GLASS).execute("urnPact");
        t.assertFalse(b.data.getBoolean("urnPact"), "An unexpanded urn is insufficient");
        p.getInventory().setItem(2, LeonardsUrnItem.upgrade(basic, urn(Items.PACKED_ICE)));
        new Ledger(b, GLASS).execute("urnPact");
        new Ledger(b, GLASS).execute("urnPact");
        new Ledger(b, GLASS).execute("urnKINDRED");
        t.assertTrue(UrnArts.chosen(b) == UrnArts.Art.KINDRED && p.getInventory().countItem(heart) == 1,
                "Single pact payment unlocks discipline");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "glass_spirit")
    public static void oneTitheVisionAndNoGuestRetaliation(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        focus(b);
        var altar = ExpeditionTests.altar(t.getLevel(), p.blockPosition().offset(-2, 0, -3));
        p.getInventory().add(new ItemStack(Items.PACKED_ICE));
        b.data.putBoolean("lesson_RIME", true);
        new Ledger(b, GLASS).execute("traceTithe");
        t.assertTrue(altar.power() == 4500 && Divination.spendVision(p) && !Divination.spendVision(p), "Vision spent once");
        var baba = WitcheryEntities.BABA_YAGA.get().create(t.getLevel());
        baba.invite(p, b.character.key());
        float health = p.getHealth();
        t.assertFalse(baba.hurt(p.damageSources().playerAttack(p), 10), "Teacher cannot be farmed");
        t.assertTrue(p.getHealth() == health, "No thorns during the lesson");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void shelterAndNeedleHaveDifferentCostsAndCooldowns(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putBoolean("lesson_SIGHT", true);
        b.data.putString("urnArt", "NEEDLE");
        var needle = UrnArts.prepare(p, 0, 4);
        var shot = art.arcane.witchery.entity.ThrownBrew.forUrnSpell(t.getLevel(), p, splash(Items.PACKED_ICE));
        double speed = shot.getDeltaMovement().length();
        needle.aim(shot);
        t.assertTrue(needle.cost() == 6 && Math.abs(shot.getDeltaMovement().length() - 1.5 * speed) < .00001,
                "Needle trades power for speed");
        b.data.putBoolean("lesson_WAX", true);
        b.data.putString("urnArt", "SHELTER");
        UrnArts.prepare(p, 0, 4).paid(p);
        t.assertTrue(p.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "First guard");
        UrnArts.prepare(p, 1, 4).paid(p);
        t.assertFalse(p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "No instant refresh");
        t.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.vampirism.Vampirism;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.Ledger.Section.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class FieldcraftTests {
    private static final String ROOM = "qa_coven_arena";
    private static void link(Chronicle b, EstateStation.Kind kind, int x) {
        var pos = b.player.blockPosition().offset(x, 0, -2);
        b.player.level().setBlockAndUpdate(pos, kind.block().defaultBlockState());
        Homestead.link(b, kind, pos);
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void overlappingIngredientsDoNotCountTheSameUnitTwice(GameTestHelper t) {
        var broad = net.minecraft.world.item.crafting.Ingredient.of(Items.GOLD_INGOT, Items.IRON_INGOT);
        var gold = net.minecraft.world.item.crafting.Ingredient.of(Items.GOLD_INGOT);
        var stack = new ItemStack(Items.GOLD_INGOT, 2);
        var supplied = java.util.List.of(stack, new ItemStack(Items.IRON_INGOT));
        var result = RitualStudy.match(java.util.List.of(broad, gold, gold, gold), supplied);
        t.assertTrue(result[0] && result[1] && result[2] && !result[3] && stack.getCount() == 2, "One item per offering");
        var b = PerkTests.reader(t);
        var rows = new Ledger(b, CIRCLES).view().lines();
        t.assertTrue(rows.stream().anyMatch(r -> r.label().contains("rite of")), "Loaded real rite recipes");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void chapterPrizesAreSingleUse(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var first = FieldNotes.GOALS.values().iterator().next();
        var key = "prize_" + first.key();
        var inventory = b.player.getInventory();
        new Ledger(b, GUIDE).execute(key);
        t.assertTrue(!b.data.contains(key), "No early claim");
        for (var goal : FieldNotes.GOALS.values()) if (goal.chapter().equals(first.chapter())) FieldNotes.mark(b, goal.key());
        var page = new Ledger(b, GUIDE);
        page.execute(key);
        page.execute(key);
        new Ledger(b, GUIDE).execute(key);
        t.assertTrue(b.data.getBoolean(key) && inventory.countItem(WitcheryItems.LUCID_THREAD.get()) == 1
                && inventory.countItem(Items.EXPERIENCE_BOTTLE) == 3, "Prize paid once");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void speciesSampleAndSingleUsePoppet(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.add(ChronicleRules.Deed.RITE);
        var inv = p.getInventory();
        var poppet = WitcheryItems.getRequired("poppet").get();
        inv.add(new ItemStack(poppet));
        inv.add(new ItemStack(Items.LEAD));
        inv.add(new ItemStack(Items.GLASS_BOTTLE));
        new Ledger(b, HEXES).execute("tracefalse");
        var zombie = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 5));
        var skeleton = t.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(7, 2, 5));
        Threadcraft.damage(new LivingDamageEvent(zombie, p.damageSources().playerAttack(p), 2));
        t.assertTrue(b.data.getString("kinTrace").equals("minecraft:zombie") && inv.countItem(Items.GLASS_BOTTLE) == 0, "One trace");
        new Ledger(b, HEXES).execute("sewDOMINIONminecraft:skeleton");
        t.assertTrue(inv.countItem(poppet) == 1, "Stale trace did not pay");
        new Ledger(b, HEXES).execute("sewDOMINIONminecraft:zombie");
        t.assertTrue(inv.countItem(poppet) == 0 && inv.countItem(Items.LEAD) == 0 && !b.data.contains("kinTrace"), "Sewn once");
        Threadcraft.damage(new LivingDamageEvent(p, p.damageSources().mobAttack(skeleton), 1));
        t.assertTrue(b.data.getInt("threadUses") == 9, "Unrelated species ignored");
        Threadcraft.damage(new LivingDamageEvent(p, p.damageSources().mobAttack(zombie), 1));
        t.assertTrue(b.data.getInt("threadUses") == 8 && zombie.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "Trace matched");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void foremanChecksPaymentWorkerAndCooldown(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        link(b, COVENANT_HEARTH, 0);
        link(b, WITCHING_POST, 2);
        var worker = t.spawnWithNoFreeWill(WitcheryEntities.GOBLIN.get(), new BlockPos(6, 2, 5));
        worker.setAge(0);
        worker.setLeashedTo(p, false);
        var inv = p.getInventory();
        var key = "clan_MASONRY" + worker.getUUID();
        inv.add(new ItemStack(Items.COBBLESTONE, 15));
        new Ledger(b, ESTATE).execute(key);
        t.assertTrue(inv.countItem(Items.COBBLESTONE) == 15 && !worker.getPersistentData().contains("ClanRest"), "No partial payment");
        inv.add(new ItemStack(Items.COBBLESTONE, 17));
        new Ledger(b, ESTATE).execute(key);
        new Ledger(b, ESTATE).execute(key);
        t.assertTrue(inv.countItem(Items.STONE_BRICKS) == 16 && inv.countItem(Items.COBBLESTONE) == 16, "One paid order");
        worker.getPersistentData().remove("ClanRest");
        worker.dropLeash(true, false);
        new Ledger(b, ESTATE).execute(key);
        t.assertTrue(inv.countItem(Items.STONE_BRICKS) == 16, "Worker must stay available");
        inv.setItem(9, new ItemStack(Items.COAL, 50));
        inv.setItem(10, new ItemStack(Items.COAL, 35));
        inv.setItem(11, new ItemStack(Items.COAL, 4).setHoverName(net.minecraft.network.chat.Component.literal("Special")));
        t.assertTrue(ClanWork.sort(inv, true) == 14 && inv.getItem(9).getCount() == 64 && inv.getItem(11).getCount() == 4,
                "Consolidation preserves special items");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void repeatedTrialsAndDreamRewardsAreBounded(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var session = new CompoundTag();
        session.putBoolean("WHISPER", true);
        session.putBoolean("NIGHTMARE", true);
        session.putBoolean("Gift", true);
        b.data.putInt("memories", 31);
        Beyond.wake(b, session);
        t.assertTrue(b.data.getInt("memories") == 32, "Dream currency cap");
        var p = b.player;
        var wake = new CompoundTag();
        wake.putBoolean("WHISPER", true);
        wake.putString("Slot", b.character.key() + "_other");
        p.getPersistentData().put("WitcheryDreamBounties", wake);
        b.data.putInt("memories", 0);
        DreamBounties.wake(p);
        t.assertTrue(b.data.getInt("memories") == 0 && !p.getPersistentData().contains("WitcheryDreamBounties"), "No cross-profile claims");
        b.data.putInt("depth", 3);
        b.data.putInt("ascent", 9);
        b.data.putBoolean("corrupt", true);
        t.assertTrue(Beyond.pressure(b.data) == 9, "Difficulty limit");
        Adventures.cleared(b, 3, 1, -1);
        t.assertTrue(Beyond.pressure(b.data) == 0 && b.data.getInt("depth") == 0 && b.data.getInt("laps") == 1, "Return to normal");
        int threads = p.getInventory().countItem(WitcheryItems.LUCID_THREAD.get());
        Adventures.cleared(b, 3, 1, -1);
        t.assertTrue(threads == 4 && threads == p.getInventory().countItem(WitcheryItems.LUCID_THREAD.get()), "No repeated circuit prize");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void bankingAndPatronTermsDoNotGrantFreeProgress(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var blood = WitcheryPlayerDataProvider.get(p).orElseThrow(IllegalStateException::new);
        blood.setVampireLevel(1);
        blood.setBloodPower(0);
        int feeds = b.count(ChronicleRules.Deed.FEED);
        t.assertTrue(!Vampirism.restoreStored(p, 251) && !Vampirism.restoreStored(p, -1), "Bounded transfer");
        t.assertTrue(Vampirism.restoreStored(p, 100) && blood.getBloodPower() == 100, "Restore");
        t.assertTrue(b.count(ChronicleRules.Deed.FEED) == feeds && blood.getVampireLevel() == 1, "Transfers grant no deeds");
        b.data.putString("patron", "SOULS");
        b.data.putString("termsSOULS", "Loyal");
        b.data.putInt("debt", 1);
        Lineages.repay(b);
        Lineages.repay(b);
        t.assertTrue(b.data.getInt("debt") == 0 && b.data.getInt("honourSOULS") == 1
                && Adventures.rep(b, Adventures.Court.INFERNAL) == 1, "One real payment");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "fieldcraft")
    public static void veteransKeepTheirServiceHistory(GameTestHelper t) {
        var b = PerkTests.reader(t);
        b.data.putString("path", "NECROMANCER");
        b.data.putInt("circleRank", 3);
        link(b, COVENANT_HEARTH, 0);
        link(b, SOUL_FORGE, 2);
        var p = b.player;
        var mob = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 5));
        InfernalInfusion.bind(mob, p);
        var enemy = t.spawnWithNoFreeWill(EntityType.SPIDER, new BlockPos(8, 2, 5));
        var tag = mob.getPersistentData();
        tag.putUUID("RetinueKeeper", p.getUUID());
        tag.putString("RetinueSlot", b.character.key());
        tag.putString("RetinueRole", "SHIELD");
        for (int i = 0; i < 16; i++) GraveHost.killed(p, mob, enemy);
        p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
        new Ledger(b, HOST).execute("rebuild" + mob.getUUID());
        t.assertTrue(tag.getInt("HostKills") == 16 && tag.getBoolean("HostKnot"), "Veteran unlocked prepaid reconstruction");
        var item = new ItemStack(WitcheryItems.SOUL_RELIQUARY.get());
        t.assertTrue(SoulReliquary.seal(p, item, mob, b.character), "Seal");
        var key = item.getTagElement("WitcheryClaim").getUUID("Key").toString();
        var snapshot = SoulReliquary.Vault.get(p).save(new CompoundTag()).getCompound("Claims")
                .getCompound(key).getCompound("Entity").getCompound("ForgeData");
        t.assertTrue(snapshot.getInt("HostKills") == 16 && snapshot.getBoolean("HostKnot"), "Service records travel with the body");
        t.succeed();
    }
}

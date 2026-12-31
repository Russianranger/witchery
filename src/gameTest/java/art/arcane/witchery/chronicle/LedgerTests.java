package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.registry.WitcheryItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.Ledger.Section.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class LedgerTests {
    private static final String ROOM = "qa_coven_arena";
    private static void link(Chronicle b, EstateStation.Kind kind, int x) {
        var pos = b.player.blockPosition().offset(x, 0, -1);
        b.player.level().setBlockAndUpdate(pos, kind.block().defaultBlockState());
        Homestead.link(b, kind, pos);
    }

    @GameTest(template = ROOM, batch = "ledger_guard")
    public static void ledgerCannotActForAnotherProfile(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        link(b, COVENANT_HEARTH, 0);
        p.getInventory().add(new ItemStack(Items.BREAD, 2));
        new Ledger.Request(ESTATE.ordinal(), b.character.key(), "bread").handle(p);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(WitcheryItems.FIELD_GRIMOIRE.get()));
        for (String slot : new String[]{"", "other"}) new Ledger.Request(ESTATE.ordinal(), slot, "bread").handle(p);
        new Ledger.Request(-1, b.character.key(), "bread").handle(p);
        new Ledger.Request(999, b.character.key(), "bread").handle(p);
        t.assertTrue(p.getInventory().countItem(Items.BREAD) == 2 && b.data.getInt("provisions") == 0,
                "Bad sections, no book and stale slots do not spend supplies");
        var stack = p.getInventory().items.stream().filter(s -> s.is(Items.BREAD)).findFirst().orElseThrow();
        stack.setHoverName(net.minecraft.network.chat.Component.literal("Special bread"));
        new Ledger(b, ESTATE).execute("bread");
        t.assertTrue(stack.getCount() == 2 && b.data.getInt("provisions") == 0, "Reject custom ingredients");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_rite")
    public static void studyThenSpendOneSeal(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putInt("circleRank", 2);
        link(b, COVENANT_HEARTH, 0);
        link(b, ARCANE_LIBRARY, 1);
        b.add(ChronicleRules.Deed.RITE);
        p.getInventory().add(new ItemStack(Items.BOOK));
        p.getInventory().add(new ItemStack(Items.REDSTONE, 2));
        new Ledger(b, CIRCLES).execute("studyAMPLIFICATION");
        new Ledger(b, CIRCLES).execute("castAMPLIFICATION");
        new Ledger(b, CIRCLES).execute("castAMPLIFICATION");
        t.assertTrue(b.data.getString("prepared").equals("AMPLIFICATION")
                && p.getInventory().countItem(Items.REDSTONE) == 1, "Only one preparation");
        Witchcraft.completed(p, p.blockPosition(), 0);
        t.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)
                && !b.data.contains("prepared") && b.data.getBoolean("goal_modifier"), "Spend seal on success");
        p.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
        Witchcraft.completed(p, p.blockPosition(), 0);
        t.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Single use");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_pact")
    public static void patronDebtAndTrade(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putInt("circleRank", 3);
        b.data.putString("path", "DEMONOLOGIST");
        link(b, COVENANT_HEARTH, 0);
        link(b, BINDING_CHAMBER, 1);
        p.getInventory().add(new ItemStack(Items.BLAZE_POWDER, 2));
        new Ledger(b, PACT).execute("pledgeEMBERS");
        new Ledger(b, PACT).execute("invokeEMBERS0");
        t.assertTrue(b.data.getInt("debt") == 1 && p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE),
                "Patron boon adds debt");
        new Ledger(b, PACT).execute("invokeEMBERS1");
        t.assertTrue(b.data.getInt("debt") == 1 && b.remaining("pactEnd") > 0, "No immediate second invocation");
        PathPerks.bargain(p);
        t.assertTrue(b.data.getInt("debt") == 0 && b.data.getBoolean("goal_repay"), "Real bargain callback repays debt");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_route")
    public static void routesAndLegendState(GameTestHelper t) {
        var b = PerkTests.reader(t);
        b.data.putInt("depth", 1);
        b.data.putBoolean("corrupt", true);
        Adventures.cleared(b, 2, 1, -1);
        Adventures.cleared(b, 1, -1, -1);
        t.assertTrue(b.data.getInt("depth") == 1, "Ordinary charts or later stages cannot skip rooms");
        for (int i = 1; i <= 3; i++) Adventures.cleared(b, i, i, -1);
        t.assertTrue(b.data.getBoolean("circuit") && b.data.getInt("depth") == 0
                && Beyond.pressure(b.data) == 0 && b.data.getInt("laps") == 1, "Full circuit resets pressure");
        Adventures.cleared(b, 3, 3, -1);
        t.assertTrue(b.player.getInventory().countItem(WitcheryItems.LUCID_THREAD.get()) == 4, "No double circuit prize");
        var boss = art.arcane.witchery.registry.WitcheryEntities.NIGHT_ADVERSARY.get().create(t.getLevel());
        boss.challenge(b, Faction.VEIL, true);
        boss.legend(3);
        var data = boss.saveWithoutId(new CompoundTag());
        var loaded = art.arcane.witchery.registry.WitcheryEntities.NIGHT_ADVERSARY.get().create(t.getLevel());
        loaded.load(data);
        t.assertTrue(loaded.getName().getString().contains("Last Sister") && loaded.getMaxHealth() == boss.getMaxHealth(),
                "Legend survives reload");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_read")
    public static void catalogueAndNetwork(GameTestHelper t) {
        var b = PerkTests.reader(t);
        for (var page : Ledger.Section.values()) {
            var view = new Ledger(b, page).view();
            if (page == Ledger.Section.GUIDE) t.assertTrue(view.lines().size()==253,"Original entries and seals");
            if (page == Ledger.Section.MASTERY) t.assertTrue(view.lines().size()==42,"Mastery entries and seals");
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                view.write(buf);
                t.assertTrue(buf.readableBytes() < 100000 && view.equals(Ledger.View.read(buf)) && !buf.isReadable(),
                        "Client round-trip " + page);
            } finally { buf.release(); }
        }
        t.assertTrue(FieldNotes.GOALS.size() == 273, "All field notes");
        for (var goal : FieldNotes.GOALS.values()) {
            var id = ResourceLocation.parse("witchery:chronicle/ledger/" + goal.key().toLowerCase(java.util.Locale.ROOT));
            t.assertTrue(b.player.server.getAdvancements().getAdvancement(id) != null, "Reachable advancement " + id);
        }
        b.player.getInventory().add(new ItemStack(WitcheryItems.LUCID_THREAD.get()));
        FieldNotes.scan(b);
        b.add(ChronicleRules.Deed.HERB);
        t.assertTrue(b.data.getBoolean("goal_carry_lucid_thread") && b.data.getBoolean("goal_herb1"), "Item and deed callbacks");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_shift")
    public static void rosterAndPaidShift(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var roster = new ListTag();
        var entry = new CompoundTag();
        entry.putString("WitchName", "Rhea");
        roster.add(entry);
        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).put("WITCCoven", roster);
        link(b, COVENANT_HEARTH, 0);
        var power = ExpeditionTests.altar(t.getLevel(), p.blockPosition().offset(-3, 0, -4));
        p.getInventory().add(new ItemStack(Items.BREAD, 1));
        new Ledger(b, ESTATE).execute("bread");
        var council = new Ledger(b, COUNCIL);
        council.execute(council.rows.stream().filter(r -> r.label().contains("WARDEN")).findFirst().orElseThrow().key());
        Homestead.work(b);
        Homestead.work(b);
        t.assertTrue(b.data.getInt("shifts") == 1 && b.data.getInt("provisions") == 3 && power.power() == 4950,
                "One eligible shift draws one meal and exactly 50 altar power");
        t.assertTrue(p.getInventory().countItem(Items.IRON_NUGGET) == 1 && b.data.getCompound("staff_Rhea").getInt("loyalty") == 1,
                "A real recruit earns loyalty and goods");
        b.data.remove("nextShift");
        p.level().setBlockAndUpdate(p.blockPosition().north().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        Homestead.work(b);
        t.assertTrue(b.data.getInt("shifts") == 1 && power.power() == 4950, "Redstone disables shifts");
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_recovery")
    public static void rotateAnExistingClaim(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putString("path", "NECROMANCER");
        var mob = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 5));
        InfernalInfusion.bind(mob, p);
        mob.addEffect(new MobEffectInstance(WitcheryEffects.MORTAL_COIL.get(), 600));
        var original = new ItemStack(WitcheryItems.SOUL_RELIQUARY.get());
        var spare = original.copy();
        t.assertTrue(SoulReliquary.seal(p, original, mob, b.character), "Can seal");
        String key = original.getTagElement("WitcheryClaim").getUUID("Key").toString();
        var vault = SoulReliquary.Vault.get(p);
        long expiry = vault.save(new CompoundTag()).getCompound("Claims").getCompound(key).getLong("CoilEnd");
        t.assertTrue(!SoulReliquary.recover(PerkTests.reader(t), key, spare), "No theft");
        t.assertTrue(SoulReliquary.recover(b, key, spare), "Recover");
        String next = spare.getTagElement("WitcheryClaim").getUUID("Key").toString();
        var records = vault.save(new CompoundTag()).getCompound("Claims");
        t.assertTrue(!records.contains(key) && !next.equals(key) && expiry > 0 && records.getCompound(next).getLong("CoilEnd") == expiry,
                "Rotate exactly once and preserve lifetime");
        var pos = t.absolutePos(new BlockPos(7, 2, 6));
        p.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        p.level().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        p.level().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        t.assertTrue(!SoulReliquary.release(p, original, pos, b.character), "Old key rejected");
        t.assertTrue(t.getLevel().getEntity(mob.getUUID()) == null, "Sealed entity removed");
        t.assertTrue(SoulReliquary.release(p, spare, pos, b.character), "Replacement seal releases on clear ground");
        var deployed = (net.minecraft.world.entity.Mob) t.getLevel().getEntity(mob.getUUID());
        t.assertTrue(deployed != null && InfernalInfusion.owns(deployed, p) && !spare.hasFoil(), "One restored troop");
        deployed.discard();
        t.succeed();
    }

    @GameTest(template = ROOM, batch = "ledger_weave")
    public static void barkGrowsWithTimeAndCost(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        b.data.putInt("circleRank", 3);
        link(b, COVENANT_HEARTH, 0);
        link(b, SOUL_FORGE, 1);
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        p.getInventory().add(new ItemStack(WitcheryItems.BARK_GRAFT.get()));
        new Ledger(b, WEAVE).execute("lineBARK");
        p.setOnGround(true);
        for (int i = 0; i < 8; i++) Lineages.tick(b);
        var tag = Lineages.lining(b);
        t.assertTrue(tag != null && tag.getInt("shield") == 4, "Rooted charge capped");
        p.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 2));
        new Ledger(b, WEAVE).execute("growLiving Bark1");
        t.assertTrue(Lineages.tier(tag) == 2 && tag.getInt("shield") == 0 && !p.getInventory().contains(new ItemStack(Items.AMETHYST_SHARD)), "Paid growth");
        t.succeed();
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class CrossroadsTests {
    private static final String ROOM = "qa_coven_arena";

    @GameTest(template = ROOM)
    public static void routeMemoryIsPerCharacter(GameTestHelper t) {
        var d = new CompoundTag();
        t.assertTrue(!RouteRules.credit(d, "") && RouteRules.credit(d, "run"), "Require a real map ID");
        d.remove("routeClue");
        t.assertTrue(!RouteRules.credit(d.copy(), "run") && RouteRules.credit(new CompoundTag(), "run"),
                "Replays blocked, separate participants eligible");
        t.assertTrue(RouteRules.mask(0, 3, 3) == 17 && RouteRules.mask(0, 3, 1) == 21, "Primary affix survives echo");
        var b = PerkTests.reader(t);
        var session = new CompoundTag();
        session.putBoolean("WHISPER", true);
        Beyond.wake(b, session);
        t.assertTrue(b.data.getBoolean("routeClue") && b.data.getInt("memories") == 1, "Dream grants one clue");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void counterAndCalendar(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var d = b.data;
        d.putInt("hunt", 10000);
        d.putLong("ordealEnd", b.clock() + 1000);
        d.putInt("ordealStart", 9998);
        Adventures.migrateTrial(b);
        t.assertTrue(d.getInt("ordealKills") == 2 && !d.contains("ordealStart"), "Migrate partial capped hunts");
        Adventures.clearTrial(d);
        t.assertTrue(!d.contains("ordealEnd") && !d.contains("ordealKills") && d.getInt("hunt") == 10000, "Independent cleanup");
        for (int i = 0; i < 7; i++)
            t.assertTrue(Adventures.Omen.on(i) != Adventures.Omen.on(i + 8), "New moon pairing");
        t.assertTrue(Adventures.Omen.on(7) == Adventures.Omen.on(15), "Predictable eclipses");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void localWorkIsBoundedAndSingleUse(GameTestHelper t) {
        var b = PerkTests.reader(t);
        LocalAffairs.accept(b, new LocalAffairs.Site(LocalAffairs.Job.WILD, b.player.blockPosition()));
        LocalAffairs.help(b, 2);
        LocalAffairs.help(b, 2);
        t.assertTrue(b.data.getInt("aid") == 3, "Assistance capped");
        var page = new Ledger(b, Ledger.Section.LOCAL);
        var sponsor = LocalAffairs.sponsor(b);
        LocalAffairs.settle(page, sponsor);
        LocalAffairs.settle(page, sponsor);
        t.assertTrue(!LocalAffairs.active(b) && b.data.getInt("orders") == 1 && b.data.getBoolean("goal_localOrder"),
                "One settlement and one journal entry");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void shelterHasOneOwner(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var z = EntityType.ZOMBIE_VILLAGER.create(t.getLevel());
        z.setPos(b.player.position());
        z.setSecondsOnFire(3);
        z.addEffect(new MobEffectInstance(WitcheryEffects.RIMEGLASS.get(), 240));
        Frost.splash(b.player, z, z.position());
        t.assertTrue(!z.isOnFire() && z.hasEffect(MobEffects.FIRE_RESISTANCE)
                && Frost.protectedFrom(b.player, z) && !z.isConverting(), "Shelter does not bypass curing");
        var partner = PerkTests.reader(t);
        Frost.splash(partner.player, z, z.position());
        t.assertTrue(!Frost.protectedFrom(partner.player, z), "No takeover");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void drawHasARecovery(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var s = EntityType.SKELETON.create(t.getLevel());
        s.setPos(b.player.position());
        s.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        s.addEffect(new MobEffectInstance(WitcheryEffects.RIMEGLASS.get(), 240));
        s.startUsingItem(InteractionHand.MAIN_HAND);
        Frost.splash(b.player, s, s.position());
        t.assertTrue(!s.isUsingItem(), "First draw interrupted");
        s.startUsingItem(InteractionHand.MAIN_HAND);
        Frost.splash(b.player, s, s.position());
        t.assertTrue(s.isUsingItem(), "Cannot stunlock");
        t.succeed();
    }
}

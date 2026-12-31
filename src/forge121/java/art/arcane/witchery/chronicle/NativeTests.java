package art.arcane.witchery.chronicle;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.gametest.GameTestHolder;
import static art.arcane.witchery.chronicle.NativeWitchery.*;

@net.minecraftforge.gametest.GameTestDontPrefix
@GameTestHolder(namespace = "witchery")
public final class NativeTests {
    // Mojang's default server mock always reports creative. Use its connection on a survival character.
    private static net.minecraft.server.level.ServerPlayer reader(GameTestHelper t) {
        var level=t.getLevel();
        var p=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Reader"),
                net.minecraft.server.level.ClientInformation.createDefault());
        p.connection=t.makeMockServerPlayerInLevel().connection;
        p.setPos(t.absolutePos(new net.minecraft.core.BlockPos(4,2,4)).getBottomCenter());
        return p;
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void twineAcceptsTipOrCore(GameTestHelper t) {
        var p=reader(t);
        var wand=new ItemStack(NativeWorkshop.WAND.get());
        var table=(NativeWorkshop)wand.getItem();
        var tip=NativeWorkshop.Part.FUNERAL_WICK_TIP;
        var core=NativeWorkshop.Part.LOOKING_GLASS_CORE;
        var a=NativeWorkshop.PARTS.get(tip).get();
        var b=NativeWorkshop.PARTS.get(core).get();
        table.exchange(p,wand,new ItemStack(THREAD.get()));
        table.exchange(p,wand,new ItemStack(a));
        table.exchange(p,wand,new ItemStack(b));
        t.assertTrue(core.in(NativeWorkshop.read(wand)) && !tip.in(NativeWorkshop.read(wand))
                && p.getInventory().contains(new ItemStack(a)), "Two-word tip returned");
        table.exchange(p,wand,new ItemStack(a));
        t.assertTrue(!core.in(NativeWorkshop.read(wand)) && tip.in(NativeWorkshop.read(wand))
                && p.getInventory().contains(new ItemStack(b)), "Two-word core returned");
        t.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void oathProgressAndProof(GameTestHelper t) {
        var p=reader(t);
        var d=NativeJournal.book(p);
        var path=ChronicleRules.Path.HEDGE;
        d.putInt("path",path.ordinal());
        d.putInt(path.name(),path.threshold(6));
        var a=new OathPlay(p,d);
        t.assertTrue(a.choose(Oath.HAG,"") && !a.choose(Oath.GREENWARDEN,""),"One branch");
        t.assertTrue(!a.choose(Oath.MALEFICE,"") && a.choose(Oath.SCAPEGOAT,"") && a.choose(Oath.MALEFICE,""),"Sequential");
        t.assertTrue(!a.choose(Oath.THE_CROOKED_HOUSE,""),"Proof needed");
        a.prove(Oath.HAG);
        t.assertTrue(a.choose(Oath.THE_CROOKED_HOUSE,"") && new OathPlay(p,d.copy()).has(Oath.THE_CROOKED_HOUSE),"Retain proof");
        t.assertTrue(OathBook.completed(d,path)==3,"Proof and choices recorded");
        int before=p.getInventory().countItem(Items.EXPERIENCE_BOTTLE);
        a.record(path,"core");
        a.record(path,"tip");
        a.record(path,"tip");
        t.assertTrue(p.getInventory().countItem(Items.EXPERIENCE_BOTTLE)==before+3,"One mastery reward");
        t.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void hollowAndWick(GameTestHelper t) {
        var p=reader(t);
        var d=NativeJournal.book(p);
        var path=ChronicleRules.Path.NECROMANCER;
        d.putInt("path",path.ordinal()); d.putInt(path.name(),path.threshold(6));
        var a=new OathPlay(p,d);
        t.assertTrue(!p.isInvertedHealAndHarm(),"No silent change");
        d.putString(OathBook.key(path,3),"LICH"); d.putString("vowBody",path.name()); d.putString("vessel","Hollow");
        t.assertTrue(p.isInvertedHealAndHarm(),"Potion inversion");
        p.setHealth(4);
        t.assertTrue(a.fitting("funeral_wick_tip") && a.wound(p.damageSources().wither(),4)==0 && p.getHealth()==4,"Wick");
        t.assertTrue(a.wound(p.damageSources().wither(),4)==0 && p.getHealth()==6,"Wither heals");
        t.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void pathsAndHazards(GameTestHelper test) {
        for (var study : ChronicleRules.Path.values()) {
            test.assertTrue(study.rank(0) == 1 && study.rank(study.threshold(6)) == 6, "Six ranks");
            test.assertTrue(NativeBranch.side(study, false).benefit != NativeBranch.side(study, true).benefit, "Different choices");
        }
        test.assertTrue(NativeArt.values().length == 28 && NativeBranch.values().length == 14, "Every branch and active art");
        var spells = java.util.EnumSet.noneOf(NativeArt.class);
        for (var b : NativeBranch.values()) {
            test.assertTrue(spells.add(b.left) && spells.add(b.right), "Unique technique pair for " + b.title);
        }
        test.assertTrue(RouteRules.mask(0, 3, 3) == 17 && FieldRules.shelter(true) == 900, "Field rules");
        test.assertTrue(FieldRules.watchCost(5) == 128000, "Fourfold cost");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void stationAndJournal(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var pos = p.blockPosition();
        var d = NativeJournal.book(p);
        NativeJournal.station(p, pos, HEARTH.get(), InteractionHand.MAIN_HAND);
        NativeJournal.aid(p, 3);
        test.assertTrue(d.getInt("aid") == 3, "Commission progress");
        NativeJournal.station(p, pos, HEARTH.get(), InteractionHand.MAIN_HAND);
        test.assertTrue(!d.contains("day") && d.contains("won"), "Settlement");
        var payment = new ItemStack(Items.AMETHYST_SHARD);
        NativeTrials.invest(p, pos, payment);
        NativeTrials.invest(p, pos, new ItemStack(THREAD.get()));
        test.assertTrue(d.getInt("watch") == 1 && payment.isEmpty() && d.getInt("bank") == 0, "Paid ward");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void fittingExchange(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var tool = new ItemStack(NativeWorkshop.WAND.get());
        var table = (NativeWorkshop)tool.getItem();
        var swift = NativeWorkshop.PARTS.get(NativeWorkshop.Part.SWIFT_GRIP).get();
        var comet = NativeWorkshop.PARTS.get(NativeWorkshop.Part.COMET_CORE).get();
        table.exchange(p, tool, new ItemStack(swift));
        var fitting = new ItemStack(comet);
        table.exchange(p, tool, fitting);
        test.assertTrue(!fitting.isEmpty(), "Locked slot refuses exchange");
        table.exchange(p, tool, new ItemStack(THREAD.get()));
        table.exchange(p, tool, fitting);
        table.exchange(p, tool, new ItemStack(NativeWorkshop.PARTS.get(NativeWorkshop.Part.MIRROR_GRIP).get()));
        var result = NativeWorkshop.read(tool.copy());
        test.assertTrue(NativeWorkshop.Part.MIRROR_GRIP.in(result) && NativeWorkshop.Part.COMET_CORE.in(result)
                && p.getInventory().contains(new ItemStack(swift)) && fitting.isEmpty(), "Refund and copy");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void vowsAndMasteries(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var d = NativeJournal.book(p);
        var payment = new ItemStack(Items.FEATHER, 32);
        test.assertTrue(!NativeTalents.choose(p, payment) && payment.getCount() == 32, "No early charge");
        for (var study : ChronicleRules.Path.values()) {
            d.putInt("path", study.ordinal());
            d.putInt(study.name(), study.threshold(6));
            for (int i = 3; i <= 6; i++) test.assertTrue(NativeTalents.choose(p, payment), "Rank " + i);
            test.assertTrue(NativeTalents.next(d, study) == 7 && !NativeTalents.choose(p, payment), "Mastered");
            test.assertTrue(NativeTalents.cast(p, 6) == 0, "Solitary");
            var b = NativeTalents.branch(d, study);
            test.assertTrue(p.hasEffect(b.benefit) && p.hasEffect(b.drawback), "Boon with drawback");
            if (study == ChronicleRules.Path.HEDGE)
                test.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION)
                        && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "Both arts");
            p.removeAllEffects();
        }
        test.assertTrue(payment.getCount() == 4, "One payment per choice");
        p.setShiftKeyDown(true);
        var cost = new ItemStack(Items.AMETHYST_SHARD, 4);
        for (int i = 0; i < 4; i++) test.assertTrue(NativeTalents.choose(p, cost), "Retrain");
        test.assertTrue(cost.isEmpty() && NativeTalents.next(d, ChronicleRules.Path.HEDGE) == 7, "Per-study reset");
        var flint = new ItemStack(Items.FLINT, 4);
        p.setShiftKeyDown(false);
        for (int i = 0; i < 4; i++) NativeTalents.choose(p, flint);
        test.assertTrue(NativeTalents.cast(p, 6) == 200, "Keeper alone");
        p.removeAllEffects();
        NativeJournal.train(p, ChronicleRules.Path.DREAMER);
        test.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Waking Ward on training");
        p.removeAllEffects();
        NativeJournal.train(p, ChronicleRules.Path.DREAMER);
        test.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Living Art recovery");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void pledgeAndService(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var d = NativeJournal.book(p);
        var price = new ItemStack(Items.BLAZE_POWDER, 3);
        NativePatrons.use(p, price);
        NativePatrons.use(p, ItemStack.EMPTY);
        NativePatrons.use(p, ItemStack.EMPTY);
        test.assertTrue("EMBERS".equals(d.getString("patron")) && d.getInt("debt") == 1
                && price.getCount() == 1 && p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "Sign, invoke and cooldown");
        var change = new ItemStack(Items.GOLD_INGOT, 2);
        NativePatrons.use(p, change);
        test.assertTrue(change.getCount() == 2, "Reject new pledge");
        NativeJournal.station(p, p.blockPosition(), HEARTH.get(), InteractionHand.MAIN_HAND);
        NativeJournal.aid(p, 3);
        NativeJournal.station(p, p.blockPosition(), HEARTH.get(), InteractionHand.MAIN_HAND);
        test.assertTrue(d.getInt("debt") == 0, "Paid through town work");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void singleUseHost(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var other = test.makeMockServerPlayerInLevel();
        var level = test.getLevel();
        var d = NativeJournal.book(p);
        var seal = new ItemStack(RELIQUARY.get());
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
        var floor = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        level.setBlockAndUpdate(pos.below(), floor);
        level.setBlockAndUpdate(pos, air);
        level.setBlockAndUpdate(pos.above(), floor);
        level.setBlockAndUpdate(pos.above(2), air);
        p.setPos(pos.getBottomCenter().add(-2, 0, 0));
        other.setPos(pos.getBottomCenter().add(2, 0, 0));
        p.addItem(new ItemStack(Items.BONE_BLOCK));
        p.addItem(new ItemStack(THREAD.get()));
        long time = level.getDayTime();
        try {
            level.setDayTime(16000);
            test.assertTrue(!NativeHost.bind(p, seal), "Requires study");
            d.putInt("path", ChronicleRules.Path.NECROMANCER.ordinal());
            test.assertTrue(NativeHost.bind(p, seal) && !p.getInventory().contains(new ItemStack(THREAD.get())), "Paid binding");
            var duplicate = seal.copy();
            test.assertTrue(!NativeHost.deploy(p, seal, pos) && d.contains("keptGuard"), "Blocked clearance preserves claim");
            level.setBlockAndUpdate(pos.above(), air);
            test.assertTrue(!NativeHost.deploy(other, seal, pos), "Reject other keeper");
            test.assertTrue(NativeHost.deploy(p, seal, pos), "First deployment");
            var id = d.getUUID("fieldGuard");
            var guard = (net.minecraft.world.entity.Mob)level.getEntity(id);
            test.assertTrue(guard != null && NativeHost.ours(p, guard) && !NativeHost.foe(guard), "Owner and friendly fire");
            guard.setTarget(p);
            test.assertTrue(guard.getTarget() == null, "Guard may not attack its owner");
            guard.setHealth(7);
            test.assertTrue(!NativeHost.store(other, seal, guard) && NativeHost.store(p, seal, guard), "Capture owner only");
            test.assertTrue(!NativeHost.deploy(p, duplicate, pos), "Copied seal expired");
            var newKey = new ItemStack(RELIQUARY.get());
            test.assertTrue(NativeHost.bind(p, newKey) && !NativeHost.deploy(p, seal, pos), "Replacement invalidates old key");
            test.assertTrue(NativeHost.deploy(p, newKey, pos), "Re-deploy");
            var restored = (net.minecraft.world.entity.Mob)level.getEntity(id);
            test.assertTrue(restored != null && restored.getHealth() == 7 && NativeHost.ours(p, restored), "Health and identity retained");
            restored.discard();
        } finally {
            level.setDayTime(time);
        }
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void higherChoicesKeepBodyAndDebtScoped(GameTestHelper t) {
        var p=reader(t);
        var d=NativeJournal.book(p);
        var path=ChronicleRules.Path.WOLF;
        d.putInt("path",path.ordinal()); d.putInt(path.name(),path.threshold(6));
        var a=new OathPlay(p,d);
        t.assertTrue(a.choose(Oath.PACK_ALPHA,"") && a.choose(Oath.VANGUARD,""),"Pack oath");
        p.addItem(new ItemStack(Items.AMETHYST_SHARD));
        t.assertTrue(a.reverse(Oath.VANGUARD) && a.has(Oath.PACK_ALPHA),"Reversal retains the oath");
        d.putInt("debt",2); a.set("surety",300);
        t.assertTrue(!a.service(true) && a.num("debt")==1,"One repayment per Hearth order");
        d.putLong("anchor",p.blockPosition().asLong()); d.putInt("watch",1);
        t.assertTrue(!RiteBridge.watch(p,p.blockPosition(),null),"Missing watch grants no free shot");
        t.succeed();
    }
}

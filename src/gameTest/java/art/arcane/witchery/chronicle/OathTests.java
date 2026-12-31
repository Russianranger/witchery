package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.chronicle.ChronicleRules.Path;
import art.arcane.witchery.workshop.Fitting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static art.arcane.witchery.chronicle.Oath.*;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class OathTests {
    private static final String ROOM="qa_coven_arena";
    @GameTest(template=ROOM)
    public static void sevenTreesHaveExclusiveAlternatives(GameTestHelper t) {
        for (var path:Path.values()) {
            int branches=0,cores=0,tips=0;
            for (var a:values()) if (a.path==path) {
                if (a.rank<=0) {
                    t.assertTrue(Fitting.valueOf(a.name()).item()!=null,"Fitting "+a);
                    if (a.rank==0) cores++; else tips++;
                }
                if (a.rank!=3) continue;
                branches++;
                t.assertTrue(!OathBook.proof(a).isEmpty(),"Missing trial");
                for (int r=4;r<=6;r++) {
                    int choices=0;
                    for (var x:values()) if (x.parent==a && x.rank==r) choices++;
                    t.assertTrue(choices==2,"Two competing choices at "+a+" "+r);
                }
            }
            t.assertTrue(branches==2 && cores==1 && tips==2,path.title);
        }
        t.succeed();
    }
    @GameTest(template=ROOM)
    public static void grimoireChecksProofAndReversal(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.HEDGE,0,6);
        var original=Specializations.training(b,Path.HEDGE).branch();
        var a=new OathPlay(b.player,b.data);
        t.assertTrue(a.choose(GREENWARDEN,"") && !a.choose(HAG,"") && !a.choose(BARKWEAVER,""),"No switching or skipping");
        t.assertTrue(a.choose(WALKING_GARDEN,"") && !a.choose(OLD_ORCHARD,"") && a.choose(BARKWEAVER,""),"Exclusive tiers");
        t.assertTrue(!a.choose(SANCTUARY,"") && OathBook.completed(b.data,Path.HEDGE)==1,"Missing proof");
        a.prove(GREENWARDEN);
        t.assertTrue(a.choose(SANCTUARY,"") && new OathPlay(b.player,b.data.copy()).has(SANCTUARY),"Rank six persists");
        t.assertTrue(OathBook.completed(b.data,Path.HEDGE)==3,"Oath, proof and rank six");
        b.player.addItem(new ItemStack(Items.AMETHYST_SHARD));
        t.assertTrue(a.reverse(WALKING_GARDEN) && a.has(GREENWARDEN) && !a.has(BARKWEAVER) && !a.has(SANCTUARY),"Undo dependents");
        t.assertTrue(Specializations.training(b,Path.HEDGE).branch()==original,"Preserve old saves");
        t.succeed();
    }
    @GameTest(template=ROOM)
    public static void witherAndWickAreExclusive(GameTestHelper t) {
        var b=PerkTests.reader(t);
        var p=b.player;
        PerkTests.specialize(b,Path.NECROMANCER,1,6);
        var a=new OathPlay(p,b.data);
        var source=p.damageSources().wither();
        t.assertTrue(a.wound(source,4)==2 && !p.isInvertedHealAndHarm(),"No automatic transformation");
        b.data.putString(OathBook.key(Path.NECROMANCER,3),"LICH");
        b.data.putString("vowBody","NECROMANCER");
        b.data.putString("vessel","Hollow");
        p.setHealth(4);
        t.assertTrue(p.isInvertedHealAndHarm(),"Vanilla potion inversion");
        t.assertTrue(a.fitting("funeral_wick_tip") && a.wound(source,4)==0 && p.getHealth()==4 && b.data.getBoolean("wick"),"Bank once");
        t.assertTrue(b.data.getBoolean("goal_mastery_NECROMANCER_tip") && !a.fitting("white_claw_tip")
                && !b.data.getBoolean("goal_mastery_WOLF_tip"),"Credit only a successful working");
        t.assertTrue(a.wound(source,4)==0 && p.getHealth()==6,"Pulse must restore 2, got health "+p.getHealth());
        t.assertTrue(a.wound(source,4)==0 && p.getHealth()==6,"Second pulse must be capped");
        t.succeed();
    }
    @GameTest(template=ROOM)
    public static void graftConservesGrowthAndServiceConsumesOnce(GameTestHelper t) {
        var b=PerkTests.reader(t);
        var a=new OathPlay(b.player,b.data);
        var pos=t.absolutePos(new BlockPos(5,2,7));
        t.getLevel().setBlockAndUpdate(pos.below(),Blocks.FARMLAND.defaultBlockState());
        t.getLevel().setBlockAndUpdate(pos,((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).getStateForAge(7));
        t.assertTrue(a.graft(pos)&&!a.draw(pos,true,true)&&a.graft(pos),"Borrow one stage then return it");
        t.assertTrue(((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).isMaxAge(t.getLevel().getBlockState(pos)) && a.num("cutting")==0 && a.num("sap")==0,"No free growth");
        b.data.putInt("debt",2); a.set("notary",300);
        t.assertTrue(a.service() && !a.service() && a.num("debt")==1,"One payment");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void riteCostsAndCompoundBoon(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.DEMONOLOGIST,0,6);
        var a=new OathPlay(b.player,b.data);
        a.choose(PACTBROKER,""); a.choose(ON_CREDIT,""); a.choose(ADVOCATE,"");
        a.prove(PACTBROKER); a.choose(GRAND_COVENANT,"");
        b.data.putString("patron","EMBERS");
        b.player.addItem(new ItemStack(Items.BLAZE_POWDER));
        a.perform(GRAND_COVENANT);
        t.assertTrue(a.num("debt")==0 && !a.find(Items.BLAZE_POWDER).isEmpty(),"Missing second patron must cost nothing");
        b.player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.SOUL_SAND));
        a.perform(GRAND_COVENANT);
        t.assertTrue(a.live("grand") && a.num("debt")==2 && a.find(Items.BLAZE_POWDER).isEmpty() && a.find(Items.SOUL_SAND).isEmpty(),"Both fees committed");
        a.service();
        t.assertTrue(!a.live("grand") && b.player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)
                && b.player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE),"Combined boon after real settlement");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void mirrorReservationCommitsExactlyOnce(GameTestHelper t) {
        var b=PerkTests.reader(t);
        b.data.putString("path","DREAMER"); b.data.putInt("dream",2);
        b.data.putInt("study_DREAMER",15);
        var a=new OathPlay(b.player,b.data);
        a.choose(NIGHTMARE_WEAVER,""); a.choose(BORROWED_SHAPE,""); a.choose(NIGHT_TERROR,"");
        a.prove(NIGHTMARE_WEAVER); a.choose(THE_HUNGRY_MIRROR,"");
        a.add("mem",1,4); a.perform(THE_HUNGRY_MIRROR);
        t.assertTrue(a.mask(9)==1 && a.mask(9)==1 && a.num("haunt")==0,"Preview does not commit");
        a.entered(9,1);
        t.assertTrue(a.mask(9)==9 && a.num("eaten")==8 && a.num("haunt")==2,"One affix transferred");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void legacyWardAndDenDoNotOverwriteProgress(GameTestHelper t) {
        var d=new net.minecraft.nbt.CompoundTag();
        d.putInt("sanctuary",2);
        d.putLong("den",5L); d.putString("denDim","minecraft:overworld"); d.putLong("denPos",8L);
        d.putString(OathBook.key(Path.WOLF,3),"PACK_ALPHA");
        OathBook.migrate(d);
        t.assertTrue(d.getInt("sanctuary")==2 && !d.contains("oathSanctuary") && d.getLong("den")==5
                && d.getLong("oathDenPos")==8 && OathBook.physical(d,Path.WOLF),"Preserve builds and restore missing body");
        var other=new net.minecraft.nbt.CompoundTag();
        other.putLong("sanctuary",6400L);
        OathBook.migrate(other); OathBook.migrate(other);
        t.assertTrue(!other.contains("sanctuary") && other.getLong("oathSanctuary")==6400L,"A timed ward is never a purchased tier");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void retrainingKeepsBodyAndMasterySeparate(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.HEDGE,0,5);
        b.data.putInt("study_HEDGE",Path.HEDGE.threshold(6));
        Specializations.select(b,6,1);
        t.assertTrue(Specializations.training(b,Path.HEDGE).mastery()==Specializations.Mastery.LIVING,"Living Art selected");
        b.data.putString("vowBody","WOLF"); b.data.putString(OathBook.key(Path.WOLF,3),"PACK_ALPHA");
        b.data.putString(OathBook.key(Path.WOLF,4),"VANGUARD");
        art.arcane.witchery.lycanthropy.Lycanthropy.setRank(b.player,1);
        b.data.putInt("study_WOLF",Path.WOLF.threshold(6)-1);
        b.player.addItem(new ItemStack(Items.AMETHYST_SHARD,2));
        var a=new OathPlay(b.player,b.data);
        t.assertTrue(a.reverse(VANGUARD) && OathBook.physical(b.data,Path.WOLF) && a.chosen(Path.WOLF,3)==PACK_ALPHA,"Body retained");
        b.train(Path.WOLF);
        t.assertTrue(b.training(Path.WOLF)==Path.WOLF.threshold(6) && !b.data.contains("artAfter"),"Secondary training never invokes the selected profession");
        t.assertTrue(a.reverse(PACK_ALPHA) && !OathBook.physical(b.data,Path.WOLF),"Explicitly release body");
        b.train(Path.HEDGE);
        t.assertTrue(b.remaining("artAfter")>0,"Active mastery still works");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void oneOrderCannotPayMultiplePromises(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.DEMONOLOGIST,0,6);
        var a=new OathPlay(b.player,b.data);
        b.data.putString("patron","EMBERS");
        a.choose(PACTBROKER,""); a.choose(SURETY,"");
        b.data.putInt("debt",1);
        b.player.addItem(new ItemStack(Items.BLAZE_POWDER,2));
        a.set("grand",1000);
        a.perform(SURETY);
        t.assertTrue(!a.live("surety") && a.find(Items.BLAZE_POWDER).getCount()==2,"Conflicting contract preserves offering");
        b.data.remove("grand"); a.perform(SURETY);
        t.assertTrue(a.live("surety") && a.num("debt")==2,"Surety funded");
        t.assertTrue(!a.service(true) && a.num("debt")==1 && a.num("deals")==1 && b.data.getInt("honourEMBERS")==1,
                "One job and one repayment, including patron honour");
        b.data.remove("contract"); b.data.putInt("debt",0); a.set("credit",400);
        t.assertTrue(!OathBook.canChangePatron(b.data,a.now) && OathBook.debtLimit(b.data)==1,"Credit reserves debt slots");
        a.service(true);
        t.assertTrue(OathBook.debtLimit(b.data)==3 && OathBook.canChangePatron(b.data,a.now),"Service releases the reservation");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void echoesAndBorrowedNightmaresCannotBeFarmed(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.NECROMANCER,0,6);
        var a=new OathPlay(b.player,b.data);
        var m=t.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(6,2,6));
        var mark=m.getPersistentData();
        mark.putUUID("oathMaster",b.player.getUUID());
        InfernalInfusion.castImperio(b.player,m);
        t.assertTrue(!InfernalInfusion.owns(m,b.player),"Echoes cannot become permanent servants");
        int hunts=b.count(ChronicleRules.Deed.HUNT);
        ChronicleEvents.kill(b.player,m); a.killed(m,null);
        t.assertTrue(!PathPerks.hostile(b.player,m) && !a.foe(m) && b.count(ChronicleRules.Deed.HUNT)==hunts
                && a.num("soul")==0,"No echo hunting, targeting or credit");
        mark.remove("oathMaster"); mark.putBoolean("oathNightmare",true);
        b.data.putInt("haunt",2); b.data.putUUID("returningNightmare",java.util.UUID.randomUUID());
        a.killed(m,null);
        t.assertTrue(a.num("haunt")==2,"Stranger's pursuit unaffected");
        b.data.putUUID("returningNightmare",m.getUUID()); a.killed(m,null);
        t.assertTrue(a.num("haunt")==0 && !b.data.contains("returningNightmare"),"Own pursuit ends once");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void gardenCoreFeedsRegrowingWitchCrop(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.HEDGE,0,6);
        var a=new OathPlay(b.player,b.data);
        var q=b.player.blockPosition().south(2);
        var crop=(net.minecraft.world.level.block.CropBlock)art.arcane.witchery.block.WitchCrop.MANDRAKE.block();
        t.getLevel().setBlockAndUpdate(q.below(),Blocks.FARMLAND.defaultBlockState());
        t.getLevel().setBlockAndUpdate(q,crop.getStateForAge(crop.getMaxAge()));
        t.assertTrue(a.choose(GREENWARDEN,"") && a.hedge(GREENWARDEN,null,q),"Bind a Witchery crop");
        b.data.putInt("sanctuary",2);
        t.assertTrue(a.heartwood(q) && a.num("sap")==1 && !a.live("shelter"),"Donate one growth");
        t.assertTrue(a.heartwood(q) && a.num("sap")==0 && a.live("shelter") && b.data.getBoolean("rootFed")
                && b.data.getInt("sanctuary")==2,"Feed the regrowing root without overwriting a dream upgrade");
        t.assertTrue(!a.heartwood(q),"No infinite sap");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void priorProofCountsAndSealsOnlyOnce(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.HEDGE,0,6);
        b.data.putString(OathBook.key(Path.HEDGE,3),"GREENWARDEN");
        b.data.putString(OathBook.key(Path.HEDGE,6),"SANCTUARY");
        b.data.putBoolean("proof.GREENWARDEN",true);
        b.data.remove("masterySynced");
        String seal="prize_mastery_HEDGE_core";
        new Ledger(b,Ledger.Section.MASTERY).execute(seal);
        t.assertTrue(OathBook.completed(b.data,Path.HEDGE)==3 && !b.data.contains(seal),"Backfill only provable progress");
        var a=new OathPlay(b.player,b.data);
        a.record(Path.HEDGE,"core");
        a.record(Path.HEDGE,"tip");
        var page=new Ledger(b,Ledger.Section.MASTERY);
        page.execute(seal);
        page.execute(seal);
        new Ledger(b,Ledger.Section.MASTERY).execute(seal);
        t.assertTrue(b.data.getBoolean(seal) && b.player.getInventory().countItem(Items.EXPERIENCE_BOTTLE)==3,
                "Single reward across reopened pages");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void imperioRespectsOtherKeepers(GameTestHelper t) {
        var keeper=PerkTests.reader(t).player;
        var visitor=PerkTests.reader(t).player;
        var m=t.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(6,2,6));
        InfernalInfusion.castImperio(keeper,m);
        InfernalInfusion.castImperio(visitor,m);
        t.assertTrue(InfernalInfusion.owns(m,keeper) && !InfernalInfusion.owns(m,visitor),"First keeper keeps control");
        var wolf=t.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.WOLF,new BlockPos(5,2,6));
        wolf.tame(keeper);
        InfernalInfusion.castImperio(visitor,wolf);
        t.assertTrue(!InfernalInfusion.owns(wolf,visitor),"Spare tamed pets");
        t.succeed();
    }

    @GameTest(template=ROOM)
    public static void snareKeepsItsPreyWhenTheTrailChanges(GameTestHelper t) {
        var b=PerkTests.reader(t);
        PerkTests.specialize(b,Path.HUNTER,0,6);
        var a=new OathPlay(b.player,b.data);
        var first=t.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(6,2,6));
        var other=t.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.SKELETON,new BlockPos(7,2,6));
        a.mark(first);
        b.data.putString("caseType",other.getType().toString());
        t.assertTrue(!a.trap("snare",first.blockPosition()),"Wrong species");
        b.data.putString("caseType",first.getType().toString());
        t.assertTrue(a.trap("snare",first.blockPosition()) && a.fitting("white_claw_tip") && a.live("scent"),"Funded snare and scent");
        a.mark(other);
        t.assertTrue(!a.live("trailWhite"),"Rain tracking is tied to its prey");
        a.checkTrap();
        var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        t.assertTrue(first.hasEffect(slow) && !other.hasEffect(slow),"Capture the original target only");
        t.succeed();
    }
}

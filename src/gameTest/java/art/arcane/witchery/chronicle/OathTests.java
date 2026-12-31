package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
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
        t.assertTrue(!a.choose(SANCTUARY,""),"Missing proof");
        a.prove(GREENWARDEN);
        t.assertTrue(a.choose(SANCTUARY,"") && new OathPlay(b.player,b.data.copy()).has(SANCTUARY),"Rank six persists");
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
}

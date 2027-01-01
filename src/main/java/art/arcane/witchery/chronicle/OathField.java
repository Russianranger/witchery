package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import java.util.List;

import static art.arcane.witchery.chronicle.Oath.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Field operations used by both prepared actions and wand fittings. */
class OathField extends OathBook {
    OathField(ServerPlayer player, CompoundTag book) { super(player,book); }

    boolean night() { return ChronicleRules.isNight(world.getDayTime()); }
    boolean member(Mob x) { return RiteBridge.owned(p,x) || shade(x); }
    boolean shade(Mob x) {
        var t=x.getPersistentData();
        return t.hasUUID("oathMaster") && p.getUUID().equals(t.getUUID("oathMaster"))
                && RiteBridge.inProfile(p,t);
    }
    boolean lesser(Mob x) { return x!=null && foe(x) && !RiteBridge.boss(x); }
    boolean pack(Mob x) { return x instanceof Wolf w && w.isOwnedBy(p) && w.getHealth()>=w.getMaxHealth()*.4; }
    int capacity() { return has(DEATHLORD) ? ("Legion".equals(d.getString("vessel")) ? 8 : 3) : 4; }
    List<Mob> troops() { return mobs(16,this::member).stream().limit(capacity()).toList(); }
    boolean summon(EntityType<? extends Mob> type, String name, int ticks, Mob enemy) {
        if (mobs(32,this::shade).size()>=capacity() || world.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL) return false;
        var mob=type.create(world);
        if (mob==null) return false;
        for (Direction side:Direction.Plane.HORIZONTAL) {
            var q=p.blockPosition().relative(side,2);
            if (!clear(q)) continue;
            mob.setPos(Vec3.atBottomCenterOf(q));
            if (!world.noCollision(mob) || !world.getEntities(mob,mob.getBoundingBox(),Entity::isAlive).isEmpty()) continue;
            mob.setCustomName(Component.literal(name));
            var t=mob.getPersistentData();
            t.putUUID("oathMaster",p.getUUID()); RiteBridge.tagProfile(p,t);
            t.putLong("oathEnd",now+ticks);
            mob.setCanPickUpLoot(false);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.setSilent(true);
            mob.addEffect(new MobEffectInstance(FIRE_RESISTANCE,ticks));
            if (enemy!=null) t.putUUID("oathTarget",enemy.getUUID());
            if (!world.addFreshEntity(mob)) return false;
            d.putUUID("lastShade",mob.getUUID());
            return true;
        }
        return false;
    }

    // Temporary apparitions obey one owner, have no independent target selection or loot,
    // and expire by world time even if their chunk unloaded between orders.
    static void ghost(Mob mob) {
        var t=mob.getPersistentData();
        if (!t.hasUUID("oathMaster") || !(mob.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (level.getGameTime()>=t.getLong("oathEnd") ||
                !(level.getEntity(t.getUUID("oathMaster")) instanceof ServerPlayer owner) || !owner.isAlive()
                || mob.distanceToSqr(owner)>48*48) { mob.discard(); return; }
        if (mob.tickCount%5!=0) return;
        var a=RiteBridge.open(owner);
        if (a==null || !a.shade(mob)) { mob.discard(); return; }
        boolean lure=t.getBoolean("decoy");
        if (lure) {
            for (var x:a.mobs(15,a::lesser)) if (x.hasLineOfSight(mob)) x.setTarget(mob);
            return;
        }
        Mob victim=t.hasUUID("oathTarget") && level.getEntity(t.getUUID("oathTarget")) instanceof Mob x && a.foe(x) ? x : null;
        if (victim==null && t.getBoolean("backlash")) {
            if (mob.tickCount%20==0 && mob.hasLineOfSight(owner)) owner.hurt(owner.damageSources().magic(),2);
            return;
        }
        if (victim==null) victim=a.mobs(15,a::foe).stream().filter(mob::hasLineOfSight).findFirst().orElse(null);
        LivingEntity follow=victim==null ? owner : victim;
        if (mob.distanceToSqr(follow)>6) {
            Vec3 v=follow.position().subtract(mob.position()).normalize().scale(1.25);
            mob.move(MoverType.SELF,v);
        } else if (victim!=null && mob.tickCount%20==0 && mob.hasLineOfSight(victim)) {
            victim.hurt(owner.damageSources().mobAttack(mob),t.getBoolean("greater")?10:4);
        }
    }
    boolean draw(BlockPos q, boolean sap, boolean ripe) {
        if (!legal(q) || !(world.getBlockState(q).getBlock() instanceof CropBlock crop)) return false;
        var state=world.getBlockState(q);
        int age=crop.getAge(state);
        if (age==0 || ripe && !crop.isMaxAge(state) || sap && num("sap")>=8 || !RiteBridge.tend(p,q)) return false;
        if (!world.setBlockAndUpdate(q,crop.getStateForAge(age-1))) return false;
        if (sap) add("sap",1,8);
        return true;
    }
    boolean graft(BlockPos q) {
        if (!legal(q) || !(world.getBlockState(q).getBlock() instanceof CropBlock crop)) return false;
        if (num("cutting")==0) {
            if (!draw(q,false,false)) return false;
            d.putInt("cutting",1);
            return say("Cutting taken. Aim at a growing crop.");
        }
        var state=world.getBlockState(q);
        if (crop.isMaxAge(state) || !RiteBridge.tend(p,q) || !world.setBlockAndUpdate(q,crop.getStateForAge(crop.getAge(state)+1))) return false;
        d.remove("cutting"); if (d.getBoolean("rootFed")) prove(GREENWARDEN);
        return true;
    }
    boolean trap(String type,BlockPos q) {
        if (q==null || !legal(q) || live("trapTime")) return false;
        if (type.equals("snare")) {
            var prey=saved("quarry");
            if (prey==null || !lesser(prey) || !prey.getType().toString().equals(d.getString("caseType"))) return false;
            d.putUUID("snareTarget",prey.getUUID());
        } else d.remove("snareTarget");
        pin("trap",q); d.putString("trapKind",type); set("trapTime",1200);
        return true;
    }
    boolean mark(Mob x) {
        if (x==null) return false;
        if (!d.hasUUID("quarry") || !x.getUUID().equals(d.getUUID("quarry"))) {
            d.remove("tells");
            d.remove("trailWhite");
        }
        d.putUUID("quarry",x.getUUID());
        x.addEffect(new MobEffectInstance(GLOWING,200));
        return say(x.getName().getString()+" • "+x.blockPosition().toShortString());
    }
    boolean readTrace(Mob x) {
        if (x!=null && x.getLastHurtByMob() instanceof Mob attacker && foe(attacker)) x=attacker;
        if (has(BELLWARDEN)) {
            var bell=at("bell",48);
            if (bell!=null) {
                var outside=mobs(32,m->friend(m) && !m.blockPosition().closerThan(bell,10));
                say("Bell "+bell.toShortString()+" • outside "+outside.size()+
                        (outside.isEmpty()?"":" • "+outside.get(0).blockPosition().toShortString()));
                if (x==null) return true;
            }
        }
        return x!=null && foe(x) && mark(x);
    }
    boolean decant() {
        if (!live("fedOath") || num("oathVintage")>=6 || !pay(Items.GLASS_BOTTLE)) return false;
        d.remove("fedOath"); add("oathVintage",1,6);
        var v=target(x->x instanceof Villager);
        if (!d.contains("promised") && has(BLOOD_REGENT) && v!=null && !v.isBaby() && v.getLastHurtByMob()==null && night()) pledge(v);
        if (has(NOSFERATU)) for (var x:mobs(16,this::lesser)) x.getNavigation().moveTo(p,1.25);
        return true;
    }
    void pledge(Mob v) {
        d.putUUID("retainer",v.getUUID()); set("promised",12000); d.remove("served"); d.remove("ration");
    }
    boolean sign(LivingEntity recipient) {
        if (live("grand") || live("contract") || d.getString("patron").isEmpty() || num("debt")>=debtLimit(d)) return false;
        if (recipient!=null && has(PACTBROKER)) d.putUUID("recipient",recipient.getUUID());
        else d.remove("recipient");
        d.putString("signedPatron",d.getString("patron"));
        add("debt",1,3); set("contract",1200);
        d.putBoolean("relicTrigger",has(HELLSMITH) && relic());
        return say(d.getString("signedPatron")+" sealed • "+(d.getBoolean("relicTrigger")?"strike":"wound")+" within 60s");
    }
    boolean relic() {
        return d.getBoolean("boundRelic") && !live("released") && RiteBridge.relic(p,d,false);
    }
    void deliver(LivingEntity who) {
        switch (d.getString("signedPatron")) {
            case "EMBERS" -> who.addEffect(new MobEffectInstance(FIRE_RESISTANCE,900));
            case "SOULS" -> ExileEffects.add(who, new MobEffectInstance(REGENERATION,300,1));
            case "SECRETS" -> { for (var x:mobs(24,this::foe)) x.addEffect(new MobEffectInstance(GLOWING,500)); }
            case "DESIRE" -> who.addEffect(new MobEffectInstance(LUCK,1200,1));
            default -> ExileEffects.add(who, new MobEffectInstance(DAMAGE_BOOST,400));
        }
        d.remove("contract"); d.remove("recipient");
    }
    void prove(Oath branch) {
        if (has(branch) && !d.getBoolean("proof."+branch)) {
            d.putBoolean("proof."+branch,true); record(branch.path,"trial"); say("Mastery recorded • "+branch.label);
        }
    }
    boolean pendingService() { return d.contains("credit") || live("surety") || live("grand"); }
    boolean service() { return service(false); }

    /** Settle at most one obligation per order. Only the Quill redirects the goods. */
    boolean service(boolean earnedRepayment) {
        if (live("credit") || live("surety")) {
            if (live("surety")) RiteBridge.repay(p,d);
            d.remove("credit"); d.remove("surety");
            add("deals",1,3);
            if (num("debt")==0) prove(PACTBROKER);
        } else if (live("grand")) {
            deliver(p);
            d.putString("signedPatron",d.getString("otherPatron"));
            deliver(p); d.remove("grand"); d.remove("otherPatron");
        } else if (live("notary") && num("debt")>0) {
            d.remove("notary");
            RiteBridge.repay(p,d);
            return true;
        } else if (earnedRepayment && num("debt")>0) {
            RiteBridge.repay(p,d);
        }
        return false;
    }
    boolean fitting(String id) {
        Oath a=Oath.read(id.toUpperCase(java.util.Locale.ROOT));
        if (a==null || a.rank>0 || live("wandWait")) return false;
        if (a.rank==0 && (rank(a.path)<2 || !RiteBridge.eligible(p,d,a.path))) return fail("Requires this study at rank two and its entry conditions.");
        BlockPos q=aim();
        Mob x=target(this::foe);
        boolean earnsCredit=true;
        boolean ok=switch(a) {
            case GRAVEBELL_CORE -> {
                if (q==null) yield false;
                pin("post",q.above()); set("post",600); d.remove("postCount"); yield true;
            }
            case PALLBEARER_TIP -> RiteBridge.swap(p,target(m -> RiteBridge.owned(p,m) && m.getHealth()<m.getMaxHealth()));
            case FUNERAL_WICK_TIP -> {
                if (!d.getBoolean("wick")) {
                    if (live("wickCatch")) yield false;
                    set("wickCatch",600); yield say("The wick waits 30s for a Wither pulse.");
                }
                var m=target(this::member);
                if (m==null || m.getHealth()>=m.getMaxHealth()) yield false;
                RiteBridge.restoreHealth(m,6); d.remove("wick"); yield true;
            }
            case HEARTWOOD_CORE -> heartwood(q);
            case GRAFTING_KNIFE_TIP -> graft(q);
            case THORN_NEEDLE_TIP -> {
                if (!RiteBridge.bottle(p,d,true,false) || !trap("brew",q)) yield false;
                yield RiteBridge.bottle(p,d,true,true);
            }
            case INQUEST_CORE -> readTrace(target(m->foe(m)||friend(m)));
            case SILVER_TINE_TIP -> {
                if (x==null || x!=saved("quarry") || !pay(RiteBridge.silver())) yield false;
                earnsCredit=counter(x);
                if (!earnsCredit) say("Too early. The silver is spent.");
                yield true;
            }
            case BELL_TONGUE_TIP -> trap("escape",q);
            case CHALICE_CORE -> decant();
            case IVORY_FANG_TIP -> {
                var m=ally();
                if (m==null || num("oathVintage")<1 || m.getHealth()>=m.getMaxHealth() || p.getHealth()<=4) yield false;
                float cost=Math.min(4,m.getMaxHealth()-m.getHealth());
                p.setHealth(p.getHealth()-cost); RiteBridge.restoreHealth(m,cost); add("oathVintage",-1,6); yield true;
            }
            case BATS_EAR_TIP -> {
                if (q==null) yield false;
                for (var m:mobs(20,this::foe)) {
                    m.addEffect(new MobEffectInstance(GLOWING,100));
                    if (lesser(m)) m.setTarget(p);
                }
                yield true;
            }
            case MOONFANG_CORE -> {
                if (q==null && x==null) yield false;
                pin("scent",x!=null?x.blockPosition():q.above()); set("scent",1200);
                if (x!=null) mark(x); else d.remove("trailWhite");
                yield true;
            }
            case PACK_WHISTLE_TIP -> {
                if (q==null || !clear(q.above())) yield false;
                boolean any=false;
                for (var m:mobs(18,t->t instanceof TamableAnimal pet && pet.isOwnedBy(p))) {
                    if (m.getNavigation().moveTo(q.getX()+.5,q.getY()+1,q.getZ()+.5,1.4)) { m.setTarget(null); any=true; }
                }
                yield any;
            }
            case WHITE_CLAW_TIP -> {
                var m=saved("quarry");
                if (m==null || !foe(m)) yield false;
                pin("scent",m.blockPosition());
                if (!live("scent") || d.getLong("scent")<now+600) set("scent",600);
                m.addEffect(new MobEffectInstance(GLOWING,600)); set("trailWhite",600); yield true;
            }
            case COVENANT_CORE -> sign(ally());
            case NOTARYS_QUILL_TIP -> {
                if (num("debt")==0 || pendingService() || live("notary") || !RiteBridge.job(p,d)) yield false;
                set("notary",24000); yield true;
            }
            case BRIMSTONE_NAIL_TIP -> {
                if (find(Items.BLAZE_POWDER).isEmpty() || !trap("fire",q)) yield false;
                yield pay(Items.BLAZE_POWDER);
            }
            case LOOKING_GLASS_CORE -> {
                if (q==null) yield false;
                pin("echo",q.above()); set("echo",600);
                if (x!=null) mark(x);
                if (has(ORACLE)) say(RiteBridge.forecast(p,d));
                if (has(NIGHTMARE_WEAVER)) for (var m:mobs(16,this::lesser)) lure(m,q);
                yield true;
            }
            case SEERS_LENS_TIP -> {
                if (num("mem")==0) yield false;
                say(RiteBridge.forecast(p,d)); add("mem",-1,4);
                for (var m:mobs(24,this::foe)) m.addEffect(new MobEffectInstance(GLOWING,240));
                for (var m:world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(12),this::friend))
                    m.sendSystemMessage(Component.literal(RiteBridge.forecast(p,d)));
                yield true;
            }
            case DREAM_NEEDLE_TIP -> {
                if (!live("echo") || !(ally() instanceof ServerPlayer m)) yield false;
                d.putUUID("echoAlly",m.getUUID()); yield true;
            }
            default -> false;
        };
        if (ok) {
            set("wandWait",60);
            if (earnsCredit) {
                record(a.path,a.rank==0?"core":"tip");
                say(a.label+" • cast");
            }
        }
        else fail("Check aim, payment and readiness • "+a.hint);
        return ok;
    }
    long day() { return world.getServer().overworld().getDayTime()/24000; }
    void lure(Mob x,BlockPos q) { x.setTarget(null); x.getNavigation().moveTo(q.getX()+.5,q.getY()+1,q.getZ()+.5,1.25); }
    boolean counter(Mob x) {
        if (x.getTarget()==null || !x.isAggressive() && !x.isUsingItem() && x.attackAnim<=0) return false;
        x.stopUsingItem();
        if (lesser(x)) { x.setTarget(null); x.getNavigation().stop(); x.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,60,5)); }
        ExileEffects.add(x, new MobEffectInstance(WEAKNESS,100));
        add("tells",1,3); return true;
    }
    boolean heartwood(BlockPos q) {
        if (q!=null && world.getBlockState(q).getBlock() instanceof CropBlock crop) {
            // Ripe plants donate. A linked plant can receive sap while regrowing.
            if (crop.isMaxAge(world.getBlockState(q)) && !p.isShiftKeyDown()) return draw(q,true,true);
            if (!has(GREENWARDEN) || !q.equals(at("root",32)) || !legal(q) || num("sap")==0) return false;
            d.putBoolean("rootFed",true);
            set("shelter",has(OLD_ORCHARD)?2400:1200);
        } else if (num("sap")==0) return false;
        else if (has(HAG) && num("knots")>0) d.putLong("leakDay",day()+2);
        else if (!RiteBridge.bark(p)) return false;
        add("sap",-1,8); return true;
    }
}

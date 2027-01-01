package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileHealth;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static art.arcane.witchery.chronicle.Oath.*;
import static net.minecraft.world.effect.MobEffects.*;

public final class OathHooks {
    private OathHooks() {}

    public static float food(LivingEntity entity,float amount) {
        if (!(entity instanceof ServerPlayer p)) return amount;
        var a=RiteBridge.open(p);
        if (a==null || !a.has(LICH)) return amount;
        return a.hollow()?0:amount*.5f;
    }
    public static boolean harm(LivingEntity entity,int level,double scale) {
        if (!(entity instanceof ServerPlayer p)) return false;
        var a=RiteBridge.open(p);
        var path=ChronicleRules.Path.NECROMANCER;
        if (a==null || !a.active(path) || a.rank(path)<2 || a.hollow()) return false;
        // Keep low-rank attunement distinct from full undead inversion.
        if (!a.live("witherRecovery")) {
            float base=a.has(LICH)?3:2;
            RiteBridge.restoreHealth(p,Math.min(8,(float)(base*(1<<Math.max(0,Math.min(3,level)))*scale)));
            a.set("witherRecovery",40);
        }
        return true;
    }
    public static boolean lich(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer p)) return false;
        var a=RiteBridge.open(p);
        return a!=null && a.has(LICH);
    }
    public static boolean moon(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && a.has(MOON_EATER) && a.live("moonHold");
    }
    public static boolean mist(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && a.live("mistOath");
    }
    public static boolean shade(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && a.has(ECLIPSE) && a.live("eclipse") && a.at("eclipse",14)!=null;
    }
    public static void raised(ServerPlayer p,Mob m) {
        var a=RiteBridge.open(p);
        if (a!=null) a.raised(m);
    }
    public static void spell(ServerPlayer p,net.minecraft.world.entity.Entity bolt) {
        var a=RiteBridge.open(p);
        if (a==null) return;
        if (a.live("tempered") && a.relic() && a.has(TEMPER)) { a.deliver(p); a.d.remove("tempered"); }
        var m=a.saved("conduit");
        if (bolt!=null && a.has(LICH) && m!=null && a.live("conduitLive") && a.member(m) && p.hasLineOfSight(m)) {
            var pos=m.getEyePosition().add(p.getLookAngle().scale(.7));
            if (a.world.noCollision(bolt,bolt.getBoundingBox().move(pos.subtract(bolt.position())))) {
                bolt.setPos(pos); a.d.remove("conduitLive");
            }
        }
    }
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("witcherypaths")
                .executes(c->menu(c.getSource().getPlayerOrException(),""))
                .then(Commands.argument("choice",StringArgumentType.word()).executes(c->
                        menu(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"choice")))));
    }
    static int menu(ServerPlayer p,String key) {
        var a=RiteBridge.open(p);
        if (a==null || a.find(RiteBridge.guide()).isEmpty()) {
            p.sendSystemMessage(Component.literal("Open and carry your Field Grimoire.")); return 0;
        }
        boolean[] used={false};
        a.page((title,desc,id,enabled,run)->{
            if (key.isEmpty()) {
                var line=Component.literal((enabled?"◆ ":"• ")+title+" — "+desc);
                if (enabled) line.withStyle(s->s.withColor(0x8fe2c9).withClickEvent(
                        new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/witcherypaths "+id)));
                p.sendSystemMessage(line);
            } else if (enabled && !used[0] && id.equalsIgnoreCase(key)) {
                used[0]=true; run.run();
            }
        });
        if (!key.isEmpty() && !used[0]) a.say("Conditions changed. Refresh /witcherypaths.");
        return 1;
    }
    @SubscribeEvent public static void tick(LivingEvent.LivingTickEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount%10==0) {
            var a=RiteBridge.open(p);
            if (a!=null) a.tick();
        } else if (e.getEntity() instanceof Mob m && !m.level().isClientSide && m.getPersistentData().hasUUID("oathMaster")) OathField.ghost(m);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingDamageEvent e) {
        if (e.getAmount()<=0 || e.getEntity().level().isClientSide) return;
        var target=e.getEntity();
        if (target instanceof ServerPlayer p) {
            var a=RiteBridge.open(p);
            if (a!=null) ExileHealth.settle(e,a.wound(e.getSource(),e.getAmount()));
        } else if (target instanceof Mob m) {
            var d=m.getPersistentData();
            if (d.getLong("dreamPrison")>m.level().getGameTime()) { d.remove("dreamPrison"); m.removeEffect(MOVEMENT_SLOWDOWN); }
            if (e.getSource().getEntity() instanceof ServerPlayer p) {
                if (d.getLong("rendUntil")>m.level().getGameTime()) ExileHealth.settle(e,e.getAmount()*1.25f);
                var a=RiteBridge.open(p);
                if (a!=null && a.foe(m)) {
                    if (a.has(NOSFERATU) && m.getHealth()<m.getMaxHealth()) a.d.putUUID("quarry",m.getUUID());
                    a.strike(m);
                }
            }
        }
    }
    @SubscribeEvent public static void shield(ShieldBlockEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getBlockedDamage()>0) {
            var a=RiteBridge.open(p);
            if (a!=null && a.has(FURNACE_HEART) && a.relic()) a.add("heatOath",1,4);
        }
    }
    @SubscribeEvent public static void heal(LivingHealEvent e) {
        if (e.getEntity().level().isClientSide || e.getAmount()<=0) return;
        if (e.getEntity() instanceof Mob m) {
            var d=m.getPersistentData();
            if (d.getLong("stealHeal")>m.level().getGameTime() && d.hasUUID("hungerThief")
                    && ((net.minecraft.server.level.ServerLevel)m.level()).getEntity(d.getUUID("hungerThief")) instanceof ServerPlayer p
                    && p.isAlive() && p.distanceToSqr(m)<576) {
                d.remove("stealHeal"); RiteBridge.restoreHealth(p,Math.min(12,e.getAmount())); e.setAmount(0);
            }
        } else if (e.getEntity() instanceof ServerPlayer p) {
            var a=RiteBridge.open(p);
            if (a!=null && a.has(UNHOLY_COMMUNION) && !a.live("shareHeal")) {
                a.set("shareHeal",20);
                for (var guard:a.troops()) RiteBridge.restoreHealth(guard,Math.min(3,e.getAmount()/2));
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getEntity() instanceof Mob m) RiteBridge.fallen(m);
        if (e.getSource().getEntity() instanceof ServerPlayer p) {
            var a=RiteBridge.open(p);
            if (a!=null) a.killed(e.getEntity(),null);
        } else if (e.getSource().getEntity() instanceof Mob helper) {
            var p=RiteBridge.keeper(helper);
            if (p!=null) {
                var a=RiteBridge.open(p);
                if (a!=null) a.killed(e.getEntity(),helper);
            }
        }
    }
    @SubscribeEvent public static void drops(LivingDropsEvent e) {
        if (e.getEntity().getPersistentData().hasUUID("oathMaster")) e.getDrops().clear();
    }
    @SubscribeEvent public static void experience(LivingExperienceDropEvent e) {
        if (e.getEntity().getPersistentData().hasUUID("oathMaster")) e.setDroppedExperience(0);
    }
}

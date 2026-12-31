package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.brewing.BrewMixture;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.world.DreamTravel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class Frost {
    private Frost() {}
    public static boolean rime(BrewMixture mix) {
        return mix != null && mix.effects().stream().anyMatch(e -> e.effect() == WitcheryEffects.RIMEGLASS.get());
    }

    // Only direct player splashes enter this path. Clouds, taglocks and drinking stay ordinary.
    public static void splash(ServerPlayer p, LivingEntity target, Vec3 impact) {
        var b = Chronicle.get(p, false);
        if (b == null || p.isCreative() || DreamTravel.isSpiritWalking(p)) return;
        if (target == null) {
            for (var boss : p.serverLevel().getEntitiesOfClass(NightAdversary.class, new AABB(impact, impact).inflate(32))) {
                if (boss.delayCache(b, impact)) { b.notifyPlayer("Frozen reliquary • three extra seconds"); break; }
            }
            return;
        }
        if (!target.isAlive() || !target.hasEffect(WitcheryEffects.RIMEGLASS.get())) return;
        if (art.arcane.witchery.integration.ResidentCompat.zombieResident(target.getType()) && target instanceof ZombieVillager patient) {
            var state = target.getPersistentData();
            if (state.getLong("WitcheryShelterUntil") > b.clock() || b.remaining("rescueUntil") > 0) {
                b.notifyPlayer("A rescue is already in progress");
                return;
            }
            int ticks = FieldRules.shelter(p.isShiftKeyDown() && b.remaining("stillHour") > 0);
            var prior = patient.getEffect(MobEffects.FIRE_RESISTANCE);
            if (prior == null || !prior.isInfiniteDuration() && prior.getDuration() < ticks)
                patient.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks, prior == null ? 0 : prior.getAmplifier()));
            var applied = patient.getEffect(MobEffects.FIRE_RESISTANCE);
            if (applied == null || !applied.isInfiniteDuration() && applied.getDuration() < ticks) return;
            patient.clearFire();
            if (ticks == 900) b.data.remove("stillHour");
            b.data.putUUID("patient", patient.getUUID());
            b.data.putLong("rescueUntil", b.clock() + ticks);
            state.putLong("WitcheryShelterUntil", b.clock() + ticks);
            for (Mob ally : p.serverLevel().getEntitiesOfClass(Mob.class, patient.getBoundingBox().inflate(32)))
                if (ally.getTarget() == patient && ally.hasEffect(WitcheryEffects.ENSLAVED.get())
                        && InfernalInfusion.owns(ally, p)) ally.setTarget(null);
            FieldNotes.mark(b, "shelter");
            b.notifyPlayer("Hold fire • " + ticks / 20 + "s • lead to shade, weaken and use a golden apple");
            return;
        }
        if (target.getType() != EntityType.SKELETON || !(target instanceof Skeleton))
            return;
        if (!PathPerks.hostile(p, target) || !p.canAttack(target) || target.getPersistentData().getLong("WitcheryBowRest") > b.clock()) return;
        b.data.putUUID("drawMark", target.getUUID());
        b.data.putLong("drawUntil", b.clock() + 100);
        if (!shatter(b, target)) b.notifyPlayer("Rime mark • strike during the next bow draw within 5s");
    }

    static boolean shatter(Chronicle b, LivingEntity target) {
        if (b == null || !(target instanceof Skeleton skeleton) || target.getType() != EntityType.SKELETON
                || b.remaining("drawUntil") == 0 || !b.data.hasUUID("drawMark")
                || !target.getUUID().equals(b.data.getUUID("drawMark"))
                || !skeleton.isUsingItem() || !skeleton.getUseItem().is(Items.BOW)
                || !PathPerks.hostile(b.player, skeleton) || !b.player.canAttack(skeleton)
                || skeleton.getPersistentData().getLong("WitcheryBowRest") > b.clock()) return false;
        b.data.remove("drawUntil");
        skeleton.getPersistentData().putLong("WitcheryBowRest", b.clock() + 400);
        skeleton.stopUsingItem();
        b.player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, skeleton.getX(), skeleton.getEyeY(),
                skeleton.getZ(), 18, .35, .35, .35, .02);
        b.notifyPlayer("Bow draw interrupted • 20s recovery");
        return true;
    }

    public static void bolt(ServerPlayer p, LivingEntity target) {
        if (target instanceof Skeleton && !p.isCreative()) shatter(Chronicle.get(p, false), target);
    }

    static boolean protectedFrom(ServerPlayer owner, LivingEntity target) {
        if (!(target instanceof ZombieVillager)) return false;
        var b = Chronicle.get(owner, false);
        return b != null && b.remaining("rescueUntil") > 0 && b.data.hasUUID("patient")
                && target.getUUID().equals(b.data.getUUID("patient"));
    }

    private static boolean holdFire(LivingEntity source, LivingEntity target) {
        if (!(target instanceof ZombieVillager) || !(source instanceof Mob troop)
                || !troop.hasEffect(WitcheryEffects.ENSLAVED.get())) return false;
        ServerPlayer owner = InfernalInfusion.ownerOf(troop);
        return owner != null && protectedFrom(owner, target);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void target(LivingChangeTargetEvent e) {
        if (holdFire(e.getEntity(), e.getNewTarget())) e.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attack(LivingAttackEvent e) {
        if (e.getSource().getEntity() instanceof LivingEntity source && holdFire(source, e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent
    public static void cue(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof ZombieVillager v) || v.level().isClientSide || v.tickCount % 10 != 0) return;
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        long left = v.getPersistentData().getLong("WitcheryShelterUntil") - level.getGameTime();
        if (left <= 0) return;
        v.clearFire();
        level.sendParticles(left <= 100 ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE, v.getX(), v.getY(1.1),
                v.getZ(), 4, .3, .1, .3, 0);
    }
    public static void rim(ServerPlayer player) {
        var b = Chronicle.get(player, false);
        if (b != null) FieldNotes.mark(b, "frostRim");
    }
}

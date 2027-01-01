package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.BabaYaga;
import art.arcane.witchery.entity.CreatureAlignment;
import art.arcane.witchery.entity.Leonard;
import art.arcane.witchery.entity.LostSoul;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.integration.ExileHealth;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;

/** Actual Witches' Cauldron effects. Splash, gas, urn and taglock delivery share the normal brew pipeline. */
public final class OracleBrew extends MobEffect {
    public enum Kind { SIGHT, VEIL, WAX, CHOIR, RIME, ASH }
    private final Kind kind;

    public OracleBrew(Kind kind, int color) {
        super(kind == Kind.RIME ? MobEffectCategory.HARMFUL : MobEffectCategory.BENEFICIAL, color);
        this.kind = kind;
        if (kind == Kind.RIME) addAttributeModifier(Attributes.MOVEMENT_SPEED,
                "c817cc3d-f330-4f0b-9ee6-46929c1fd836", -0.20, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    @Override public boolean isDurationEffectTick(int duration, int amplifier) {
        return switch (kind) {
            case SIGHT, CHOIR -> duration % 40 == 0;
            case VEIL -> duration % 20 == 0;
            case ASH -> duration % 5 == 0;
            default -> false;
        };
    }

    @Override public void applyEffectTick(LivingEntity target, int amplifier) {
        if (target.level().isClientSide || !target.isAlive()) return;
        if (kind == Kind.ASH && target.isOnFire()) {
            target.clearFire();
            grant(target, MobEffects.FIRE_RESISTANCE, 80, 0);
            grant(target, MobEffects.MOVEMENT_SPEED, 80, Math.min(1, amplifier));
        }
        if (!(target instanceof ServerPlayer p) || p.isSpectator()) return;
        switch (kind) {
            case SIGHT -> {
                int radius = Math.min(20, 12 + 4 * amplifier);
                var foes = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(radius),
                        m -> m.isAlive() && (m instanceof LostSoul || m instanceof Leonard || m instanceof BabaYaga
                                || m instanceof Enemy && !m.hasEffect(WitcheryEffects.ENSLAVED.get())));
                for (int i = 0; i < Math.min(16, foes.size()); i++) grant(foes.get(i), MobEffects.GLOWING, 55, 0);
            }
            case VEIL -> {
                if (!p.isShiftKeyDown() || p.getDeltaMovement().horizontalDistanceSqr() > 0.004) return;
                for (var mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8),
                        m -> m.getTarget() == p && m instanceof Enemy && !CreatureAlignment.boss(m))) {
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                }
            }
            case CHOIR -> chorus(p, Math.min(3, 1 + amplifier));
            default -> {}
        }
    }

    /** Keep Forge heal events (including cancellation and reductions). Some RPG health
     * conversions can turn even a three-point pulse into a full bar. Limit only this pulse. */
    public static void restore(LivingEntity target, float amount) {
        if (!target.isAlive() || amount <= 0 || target.getHealth() >= target.getMaxHealth()
                || ExileHealth.restore(target, amount)) return;
        float limit = target.getHealth() + amount;
        target.heal(amount);
        if (target.getHealth() > limit) target.setHealth(limit);
    }

    static void chorus(ServerPlayer player, int amount) {
        var pet = FamiliarBinding.nearby(player);
        if (pet != null && pet.isAlive() && pet.getHealth() < pet.getMaxHealth()) restore(pet, amount);
        var troops = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(12),
                mob -> GraveHost.bound(player, mob) && mob.getHealth() < mob.getMaxHealth());
        for (int i = 0; i < Math.min(5, troops.size()); i++) restore(troops.get(i), amount);
    }

    static void grant(LivingEntity target, MobEffect effect, int ticks, int amplifier) {
        ExileEffects.add(target, new MobEffectInstance(effect, ticks, amplifier, false, false, true));
    }

    /** A seal catches a single boss curse. A stronger or longer draught cannot grant extra charges. */
    public static boolean intercept(ServerPlayer player) {
        if (!player.removeEffect(WitcheryEffects.WAX_SEAL.get())) return false;
        player.displayClientMessage(Component.literal("The wax seal cracks and takes the curse."), true);
        player.serverLevel().sendParticles(ParticleTypes.WAX_OFF, player.getX(), player.getEyeY(), player.getZ(),
                15, 0.4, 0.3, 0.4, 0.03);
        return true;
    }
}

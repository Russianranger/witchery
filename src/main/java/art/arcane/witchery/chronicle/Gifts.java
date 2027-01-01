package art.arcane.witchery.chronicle;

import art.arcane.witchery.block.RiteHeartBlock;
import art.arcane.witchery.block.WitchCropBlock;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileEffects;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

import static art.arcane.witchery.chronicle.ChronicleRules.*;

final class Gifts {
    private Gifts() {}

    private static void give(LivingEntity target, MobEffect effect, int seconds) {
        ExileEffects.add(target, new MobEffectInstance(effect, seconds * 20, 0, true, false));
    }

    static void cast(ServerPlayer player, Path path, int rank) {
        int seconds = 6 + 4 * Math.min(3, rank) + 2 * Math.max(0, rank - 3);
        switch (path) {
            case HEDGE -> {
                player.removeEffect(MobEffects.POISON);
                if (rank >= 2) player.removeEffect(MobEffects.HUNGER);
                herbs(player, rank);
            }
            case HUNTER -> {
                player.removeEffect(MobEffects.BLINDNESS);
                if (rank >= 2) player.removeEffect(MobEffects.DARKNESS);
                mark(player, rank, mob -> mob instanceof Enemy, MobEffects.GLOWING);
            }
            case VAMPIRE -> {
                give(player, MobEffects.INVISIBILITY, seconds);
                if (rank >= 2) give(player, MobEffects.NIGHT_VISION, 20);
                mark(player, rank, mob -> mob.getMobType() != MobType.UNDEAD, MobEffects.GLOWING);
            }
            case WOLF -> {
                give(player, MobEffects.MOVEMENT_SPEED, seconds);
                for (Wolf wolf : player.serverLevel().getEntitiesOfClass(Wolf.class,
                        player.getBoundingBox().inflate(14), wolf -> wolf.isOwnedBy(player))) {
                    give(wolf, MobEffects.MOVEMENT_SPEED, seconds);
                    if (rank >= 2 && wolf.isAlive()) OracleBrew.restore(wolf, 4);
                }
            }
            case NECROMANCER -> mark(player, rank, mob -> mob.getMobType() == MobType.UNDEAD,
                    MobEffects.MOVEMENT_SLOWDOWN, rank >= 2);
            case DEMONOLOGIST -> {
                player.clearFire();
                give(player, MobEffects.FIRE_RESISTANCE, seconds);
                if (rank >= 2) {
                    var pet = FamiliarBinding.nearby(player);
                    if (pet != null) {
                        pet.clearFire();
                        give(pet, MobEffects.FIRE_RESISTANCE, 15);
                    }
                }
            }
            case DREAMER -> {
                if (rank >= 2) player.removeEffect(MobEffects.CONFUSION);
                give(player, MobEffects.SLOW_FALLING, seconds);
                give(player, MobEffects.NIGHT_VISION, seconds + 12);
                mark(player, rank, Mob::isInvisible, MobEffects.GLOWING);
            }
        }
        chime(player);
    }

    static void assist(ServerPlayer player, TamableAnimal pet, Gift gift, int rank) {
        int seconds = 6 + 4 * rank;
        switch (gift) {
            case CAT -> {
                player.removeEffect(MobEffects.UNLUCK);
                mark(player, rank, mob -> mob instanceof Enemy, MobEffects.GLOWING);
            }
            case TOAD -> {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.HUNGER);
                herbs(player, rank);
            }
            case OWL -> {
                give(player, MobEffects.SLOW_FALLING, seconds);
                traceDrops(player, rank);
            }
            case RAVEN -> {
                mark(player, rank, mob -> mob.getMobType() == MobType.UNDEAD, MobEffects.GLOWING);
                traceDrops(player, rank);
            }
            case SNAKE -> {
                player.removeEffect(MobEffects.POISON);
                mark(player, rank, mob -> mob.getMobType() == MobType.ARTHROPOD, MobEffects.MOVEMENT_SLOWDOWN);
            }
            case WOLF -> {
                give(player, MobEffects.MOVEMENT_SPEED, seconds);
                give(pet, MobEffects.MOVEMENT_SPEED, seconds);
                mark(player, rank, mob -> mob instanceof Enemy, MobEffects.GLOWING);
            }
            case IMP -> {
                give(player, MobEffects.DIG_SPEED, seconds);
                give(player, MobEffects.FIRE_RESISTANCE, seconds);
            }
        }
        chime(player);
    }

    private static void chime(ServerPlayer player) {
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.1F);
        player.serverLevel().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1, player.getZ(),
                16, 0.4, 0.5, 0.4, 0.1);
    }

    private static void mark(ServerPlayer player, int rank, Predicate<Mob> matches, MobEffect effect) {
        mark(player, rank, matches, effect, false);
    }

    private static void mark(ServerPlayer player, int rank, Predicate<Mob> matches, MobEffect effect, boolean weaken) {
        int left = 3 * rank;
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(6 + 3 * rank),
                mob -> mob.isAlive() && !player.isAlliedTo(mob)
                        && !mob.hasEffect(art.arcane.witchery.registry.WitcheryEffects.ENSLAVED.get()) && matches.test(mob))) {
            give(mob, effect, 3 + 2 * rank);
            if (weaken) give(mob, MobEffects.WEAKNESS, 6);
            if (--left == 0) break;
        }
    }

    private static void herbs(ServerPlayer player, int rank) {
        tracePlantOrCircle(player, 3 + 2 * rank, false, true);
    }

    private static void tracePlantOrCircle(ServerPlayer player, int radius, boolean circle, boolean notify) {
        var level = player.serverLevel();
        for (var pos : BlockPos.withinManhattan(player.blockPosition(), radius, 2, radius)) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (circle ? state.getBlock() instanceof RiteHeartBlock
                    : state.getBlock() instanceof WitchCropBlock crop && crop.isMaxAge(state)) {
                trail(player, Vec3.atCenterOf(pos));
                return;
            }
        }
        if (notify) player.displayClientMessage(Component.literal("No mature witch crops within " + radius + " blocks."), true);
    }

    private static void traceDrops(ServerPlayer player, int rank) {
        var drops = player.serverLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(6 + 3 * rank), ItemEntity::isAlive);
        drops.stream().min(java.util.Comparator.comparingDouble(item -> player.distanceToSqr(item)))
                .ifPresent(item -> trail(player, item.position()));
    }

    private static void trail(ServerPlayer player, Vec3 to) {
        Vec3 from = player.getEyePosition().add(0, -0.45, 0);
        for (int step = 1; step <= 12; step++) {
            Vec3 at = from.lerp(to, step / 12.0);
            player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false, at.x, at.y, at.z,
                    1, 0.03, 0.03, 0.03, 0.001);
        }
    }

    /** A local omen once every 10 seconds while the player is watching an unresolved event. */
    static void omen(ServerPlayer player, Moon moon, int progress) {
        // Opting into a challenge only changes the watcher and their own familiar.
        switch (moon) {
            case BLOOD, GHOSTS -> {
                var dead = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(12),
                        mob -> mob.isAlive() && mob instanceof Enemy && mob.getMobType() == MobType.UNDEAD);
                if (!dead.isEmpty()) {
                    if (moon == Moon.BLOOD) trail(player, dead.get(0).position());
                    else give(player, MobEffects.NIGHT_VISION, 23);
                }
            }
            case PACK -> {
                if (progress > 0 && player.isSprinting()) give(player, MobEffects.MOVEMENT_SPEED, 5);
            }
            case BLIGHT -> {
                if (progress > 0) player.removeEffect(MobEffects.POISON);
            }
            case TRIAL, HARVEST -> {
                if (player.isShiftKeyDown()) tracePlantOrCircle(player, 5, moon == Moon.TRIAL, false);
            }
            case RIFT -> {
                if (progress > 0 && player.level().dimension() == Level.NETHER && player.isOnFire()) player.clearFire();
            }
            case COVEN -> {
                var pet = FamiliarBinding.nearby(player);
                if (pet != null) give(pet, MobEffects.DAMAGE_RESISTANCE, 10);
            }
        }

        var cue = switch (moon) {
            case BLOOD -> ParticleTypes.CRIMSON_SPORE;
            case PACK -> ParticleTypes.CLOUD;
            case BLIGHT -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case TRIAL -> ParticleTypes.ENCHANT;
            case RIFT -> ParticleTypes.SOUL_FIRE_FLAME;
            case GHOSTS -> ParticleTypes.SOUL;
            case COVEN -> ParticleTypes.WITCH;
            case HARVEST -> ParticleTypes.HAPPY_VILLAGER;
        };
        player.serverLevel().sendParticles(player, cue, false, player.getX(), player.getY() + 1, player.getZ(),
                7, 1.7, 0.45, 1.7, 0.01);
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.CreatureAlignment;
import art.arcane.witchery.familiar.FamiliarBinding;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;

import java.util.function.Consumer;

import static net.minecraft.world.effect.MobEffects.*;

/** Rank-five techniques. Only the two arts attached to the chosen branch can be invoked. */
enum PathArt {
    SUN_DEW("Sun Dew", "Clear wither and gain two extra hearts for 12s.", player -> {
        player.removeEffect(WITHER);
        give(player, ABSORPTION, 12);
    }),
    GATHERER("Gatherer’s Step", "Gain speed and haste for 15s.", both(MOVEMENT_SPEED, DIG_SPEED, 15)),
    BRAMBLE("Bramble Ring", "Slow nearby foes with Slowness III for 6s.", foes(MOVEMENT_SLOWDOWN, 6, 2)),
    ROOTS("Deep Roots", "Regenerate for 8s and protect your familiar for 15s.", player -> {
        give(player, REGENERATION, 8);
        var pet = FamiliarBinding.nearby(player);
        if (pet != null) give(pet, DAMAGE_RESISTANCE, 15);
    }),
    SNARE("Hunter’s Snare", "Slow nearby foes for 10s and leap higher for 12s.", player -> {
        hinder(player, MOVEMENT_SLOWDOWN, 10, 1);
        give(player, JUMP, 12);
    }),
    LANTERN("Lantern Eye", "See in the dark for 24s and gain haste for 12s.", player -> {
        give(player, NIGHT_VISION, 24);
        give(player, DIG_SPEED, 12);
    }),
    BASTION("Last Stand", "Resist damage for 12s and put out flames.", player -> {
        player.clearFire();
        give(player, DAMAGE_RESISTANCE, 12);
    }),
    GATE("Hold the Gate", "Weaken nearby foes for 10s.", foes(WEAKNESS, 10, 0)),
    GLIDE("Night Glide", "Gain speed and slow falling for 14s.", both(MOVEMENT_SPEED, SLOW_FALLING, 14)),
    DUSK("Dusk Shroud", "Weaken and slow nearby foes for 6s.", player -> {
        hinder(player, WEAKNESS, 6, 0);
        hinder(player, MOVEMENT_SLOWDOWN, 6, 0);
    }),
    CHALICE("Crimson Cup", "Gain four extra hearts for 10s.", player -> give(player, ABSORPTION, 10, 1)),
    FANG("Fang and Claw", "Gain strength and haste for 8s.", both(DAMAGE_BOOST, DIG_SPEED, 8)),
    HOWL("War Howl", "You, your wolves and familiar gain strength for 8s.", pack(DAMAGE_BOOST, 8)),
    DEN("Den Ward", "You, your wolves and familiar resist damage for 12s.", pack(DAMAGE_RESISTANCE, 12)),
    POUNCE("Pounce", "Leap higher for 12s and gain strength for 8s.", player -> {
        give(player, JUMP, 12, 1);
        give(player, DAMAGE_BOOST, 8);
    }),
    SILENCE("Silent Hunt", "Turn invisible and fall gently for 12s.", both(INVISIBILITY, SLOW_FALLING, 12)),
    OSSUARY("Ossuary", "Gain two extra hearts and haste for 12s.", both(ABSORPTION, DIG_SPEED, 12)),
    PURIFY("Pale Remedy", "Clear poison and wither. Regenerate for 8s.", player -> {
        player.removeEffect(POISON);
        player.removeEffect(WITHER);
        give(player, REGENERATION, 8);
    }),
    HAUNT("Haunt", "Reveal and weaken nearby foes for 10s.", player -> {
        hinder(player, GLOWING, 10, 0);
        hinder(player, WEAKNESS, 10, 0);
    }),
    WISP("Wisp Walk", "Gain Speed II and water breathing for 12s.", player -> {
        give(player, MOVEMENT_SPEED, 12, 1);
        give(player, WATER_BREATHING, 12);
    }),
    PLATE("Molten Plate", "Resist damage and gain two extra hearts for 8s.", both(DAMAGE_RESISTANCE, ABSORPTION, 8)),
    HAMMER("Forge Hammer", "Gain strength for 10s. Slow nearby foes for 5s.", player -> {
        give(player, DAMAGE_BOOST, 10);
        hinder(player, MOVEMENT_SLOWDOWN, 5, 1);
    }),
    UPDRAFT("Updraft", "Gain Jump Boost II and fall gently for 15s.", player -> {
        give(player, JUMP, 15, 1);
        give(player, SLOW_FALLING, 15);
    }),
    COAL("Coal Heart", "Clear wither. Regenerate for 10s.", player -> {
        player.removeEffect(WITHER);
        give(player, REGENERATION, 10);
    }),
    TIDE("Rising Tide", "Swim faster and gain haste for 12s.", both(DOLPHINS_GRACE, DIG_SPEED, 12)),
    THREAD("Silk Thread", "Gain speed and turn invisible for 10s.", both(MOVEMENT_SPEED, INVISIBILITY, 10)),
    SIGHT("Second Sight", "Reveal and slow nearby foes for 12s.", player -> {
        hinder(player, GLOWING, 12, 0);
        hinder(player, MOVEMENT_SLOWDOWN, 12, 0);
    }),
    DAWN("Waking Ward", "Clear blindness and darkness. Resist damage for 12s.", player -> {
        player.removeEffect(BLINDNESS);
        player.removeEffect(DARKNESS);
        give(player, DAMAGE_RESISTANCE, 12);
    });

    final String title, text;
    private final Consumer<ServerPlayer> cast;

    PathArt(String title, String text, Consumer<ServerPlayer> cast) {
        this.title = title;
        this.text = text;
        this.cast = cast;
    }

    void invoke(ServerPlayer player) { cast.accept(player); }

    private static void give(LivingEntity target, MobEffect effect, int seconds) {
        give(target, effect, seconds, 0);
    }

    private static void give(LivingEntity target, MobEffect effect, int seconds, int amplifier) {
        target.addEffect(new MobEffectInstance(effect, seconds * 20, amplifier, true, false));
    }

    private static Consumer<ServerPlayer> both(MobEffect first, MobEffect second, int seconds) {
        return player -> {
            give(player, first, seconds);
            give(player, second, seconds);
        };
    }

    private static Consumer<ServerPlayer> pack(MobEffect effect, int seconds) {
        return player -> {
            give(player, effect, seconds);
            var pet = FamiliarBinding.nearby(player);
            if (pet != null) give(pet, effect, seconds);
            for (var wolf : player.serverLevel().getEntitiesOfClass(Wolf.class, player.getBoundingBox().inflate(14),
                    wolf -> wolf.isAlive() && wolf.isOwnedBy(player) && wolf != pet)) {
                give(wolf, effect, seconds);
            }
        };
    }

    private static Consumer<ServerPlayer> foes(MobEffect effect, int seconds, int amplifier) {
        return player -> hinder(player, effect, seconds, amplifier);
    }

    private static void hinder(ServerPlayer player, MobEffect effect, int seconds, int amplifier) {
        int left = 6;
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(8),
                mob -> mob instanceof Enemy && mob.isAlive() && !mob.isAlliedTo(player) && !player.isAlliedTo(mob)
                        && !(mob instanceof TamableAnimal pet && pet.isTame()) && !CreatureAlignment.boss(mob)
                        && mob.distanceToSqr(player) <= 64)) {
            give(mob, effect, seconds, amplifier);
            if (--left == 0) break;
        }
    }
}

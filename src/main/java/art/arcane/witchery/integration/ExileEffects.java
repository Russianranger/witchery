package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Six ordinary effects do nothing to an RPG character, because Mine and Slash writes its own totals over them. When
 * Witchery grants one in the pack it also grants an RPG effect with the same length. The potion stays as the visible
 * clock, so cures, milk and every rule that looks for it keep working. Beacons and other mods are not touched.
 * The numbers live in data/witchery/mmorpg_exile_effect, where a datapack can change them.
 */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class ExileEffects {
    private enum Tonic {
        GUARD(MobEffects.DAMAGE_RESISTANCE), MIGHT(MobEffects.DAMAGE_BOOST), FRAILTY(MobEffects.WEAKNESS),
        MENDING(MobEffects.REGENERATION), WARD(MobEffects.ABSORPTION), VIGOUR(MobEffects.HEALTH_BOOST);

        private final MobEffect potion;
        private final String id = "witchery_" + name().toLowerCase(java.util.Locale.ROOT);

        Tonic(MobEffect potion) { this.potion = potion; }

        @Nullable
        private static Tonic of(MobEffect potion) {
            for (var tonic : values()) if (tonic.potion == potion) return tonic;
            return null;
        }

        /** Creatures keep ordinary health, so ordinary regeneration already heals them in full. */
        private boolean suits(LivingEntity target) { return this != MENDING || target instanceof Player; }
    }

    /** Creatures whose new shield is still empty, with the tick at which to fill it. */
    private static final Map<LivingEntity, Integer> SHIELDS = new WeakHashMap<>();
    private static boolean warned;

    private ExileEffects() {}

    /** Use this instead of {@link LivingEntity#addEffect(MobEffectInstance)} for anything Witchery grants. */
    public static boolean add(LivingEntity target, MobEffectInstance dose) { return add(target, dose, null); }

    public static boolean add(LivingEntity target, MobEffectInstance dose, @Nullable Entity source) {
        var tonic = target.level().isClientSide || !ExileCharacter.installed() ? null : Tonic.of(dose.getEffect());
        if (tonic == null || !tonic.suits(target) || !target.canBeAffected(dose)) return target.addEffect(dose, source);
        // Read the dose before Minecraft takes this instance and starts counting it down.
        int stacks = dose.getAmplifier() + 1;
        int ticks = dose.getDuration();
        boolean endless = dose.isInfiniteDuration();
        float hearts = target.getAbsorptionAmount();
        boolean added = target.addEffect(dose, source);
        try {
            if (tonic == Tonic.FRAILTY) blunt(target);
            // Golden hearts are paid in ordinary damage, so a few of them would stop a long run of RPG blows.
            if (tonic == Tonic.WARD) target.setAbsorptionAmount(hearts);
            boolean changed = ExilePack.give(source instanceof ServerPlayer caster && caster.level() == target.level() ? caster : target,
                    target, tonic.id, stacks, ticks, endless);
            // Room for the shield only appears with the next stat pass, so fill it a moment later.
            if (changed && tonic == Tonic.WARD) SHIELDS.put(target, target.tickCount + 3);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
        return added;
    }

    /** Ordinary Weakness takes a small attack to zero, and Minecraft then drops the blow before the RPG sees it. */
    private static void blunt(LivingEntity target) {
        var weakness = target.getEffect(MobEffects.WEAKNESS);
        if (weakness != null) MobEffects.WEAKNESS.removeAttributeModifiers(target, target.getAttributes(), weakness.getAmplifier());
    }

    @SubscribeEvent
    public static void fill(LivingEvent.LivingTickEvent event) {
        if (SHIELDS.isEmpty() || event.getEntity().level().isClientSide) return;
        var target = event.getEntity();
        var due = SHIELDS.get(target);
        if (due == null || target.tickCount < due) return;
        SHIELDS.remove(target);
        try {
            ExilePack.fillShield(target, Tonic.WARD.id);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
    }

    /** Milk, cures and dispels end the RPG half too. Both halves run out together on their own. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void cured(MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide) end(event.getEntity(), Tonic.of(event.getEffect()));
    }

    /** Potions end at death. */
    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered()) for (var tonic : Tonic.values()) end(event.getEntity(), tonic);
    }

    private static void end(LivingEntity target, @Nullable Tonic tonic) {
        if (tonic == null || !ExileCharacter.installed()) return;
        try {
            ExilePack.take(target, tonic.id);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
    }

    private static void warn(Throwable error) {
        if (!warned) Witchery.LOGGER.warn("Mine and Slash effects unavailable. Check the installed API version.", error);
        warned = true;
    }
}

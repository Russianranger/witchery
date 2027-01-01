package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Healing and wounds, both counted in hearts as Witchery's own numbers are. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class ExileHealth {
    private static boolean warned;

    private ExileHealth() {}

    /**
     * Heal a player through the RPG pipeline. A point restores the same share of the long RPG bar as it does of twenty
     * health, instead of a single RPG point. Returns false when Minecraft should heal as usual: without the RPG mod,
     * and for pets and servants, whose healing the pack already keeps in hearts.
     */
    public static boolean restore(LivingEntity target, float amount) {
        if (!(target instanceof ServerPlayer) || !ExileCharacter.installed()) return false;
        if (!target.isAlive() || !(amount > 0)) return true;
        try {
            return ExilePack.heal(target, amount / target.getMaxHealth());
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return false;
        }
    }

    /**
     * Show every later rule the hearts this hit will really cost. Mine and Slash settles that number on the damage
     * source and only writes it over the event at the very end, in an order that mod loading decides.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void reveal(LivingDamageEvent event) {
        float hearts = settled(event.getSource());
        if (hearts > 0) event.setAmount(hearts);
    }

    /** Change a hit for good. Editing the event alone would be undone by the RPG total. */
    public static void settle(LivingDamageEvent event, float hearts) {
        event.setAmount(hearts);
        settle(event.getSource(), hearts);
    }

    /** As {@link #settle(LivingDamageEvent, float)}, for rules that run before armor. Zero cancels the whole hit. */
    public static void settle(LivingHurtEvent event, float hearts) {
        // Keep the ordinary amount while anything is left. It still wears armor, and the RPG total replaces it.
        if (hearts <= 0 || Float.isNaN(settled(event.getSource()))) event.setAmount(Math.max(0, hearts));
        settle(event.getSource(), hearts);
    }

    /** The hearts this hit will cost, before ordinary armor when Minecraft still decides. */
    public static float wound(LivingHurtEvent event) {
        float hearts = settled(event.getSource());
        return Float.isNaN(hearts) ? event.getAmount() : hearts;
    }

    private static float settled(DamageSource source) {
        if (!ExileCharacter.installed()) return Float.NaN;
        try {
            return ExilePack.settled(source);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return Float.NaN;
        }
    }

    private static void settle(DamageSource source, float hearts) {
        if (Float.isNaN(settled(source))) return;
        try {
            ExilePack.settle(source, Math.max(0, hearts));
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
    }

    private static void warn(Throwable error) {
        if (!warned) Witchery.LOGGER.warn("Mine and Slash healing unavailable. Check the installed API version.", error);
        warned = true;
    }
}

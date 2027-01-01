package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The level of a Chronicle boss. A called boss stands wherever its player does, and the ground there may be level one. */
public final class ExileBosses {
    private static boolean warned;

    private ExileBosses() {}

    /** Match the challenger, and never fall below the level that the journal lists. Call this after the boss has joined. */
    public static void match(LivingEntity boss, ServerPlayer challenger, int listed) {
        if (!ExileCharacter.installed()) return;
        try {
            ExilePack.level(boss, Math.max(listed, ExilePack.level(challenger)));
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
    }

    /** A map boss, whatever creature it is made from. Death curses treat it as they treat Witchery's own bosses. */
    public static boolean ranked(LivingEntity target) {
        if (!ExileCharacter.installed()) return false;
        try {
            return ExilePack.boss(target);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return true;
        }
    }

    private static void warn(Throwable error) {
        if (!warned) Witchery.LOGGER.warn("Mine and Slash boss levels unavailable. Check the installed API version.", error);
        warned = true;
    }
}

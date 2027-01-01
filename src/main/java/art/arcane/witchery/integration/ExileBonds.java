package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.infusion.InfernalInfusion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Who stands behind a raised creature. Mine and Slash only recognises tamed animals, so to it a bound skeleton is one
 * more monster: maps refuse its blows, area skills cut it down and mercenaries hunt it. Three optional mixins ask here.
 */
public final class ExileBonds {
    /** Written on the apparitions an oath summons for a few seconds. */
    public static final String OATH_MASTER = "oathMaster";
    private static boolean warned;

    private ExileBonds() {}

    /** The player in this level who bound or summoned the creature. */
    @Nullable
    public static ServerPlayer owner(@Nullable Entity servant) {
        if (!(servant instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return null;
        var data = mob.getPersistentData();
        if (data.hasUUID(OATH_MASTER)) return level.getPlayerByUUID(data.getUUID(OATH_MASTER)) instanceof ServerPlayer master ? master : null;
        return InfernalInfusion.bound(mob) ? InfernalInfusion.ownerOf(mob) : null;
    }

    /** A servant of this player or of a teammate. */
    public static boolean friendly(Player player, LivingEntity target) {
        var owner = owner(target);
        if (owner == null) return false;
        if (owner == player) return true;
        try {
            return ExileCharacter.installed() && ExilePack.sameSide(player, owner);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return false;
        }
    }

    public static boolean servant(Entity entity) { return owner(entity) != null; }

    /** Maps stop monsters from hurting one another. Servants stay out of that truce, in both directions. */
    @Nullable
    public static Boolean truce(Object hit) {
        try {
            return ExilePack.truce(hit);
        } catch (LinkageError | RuntimeException error) {
            warn(error);
            return null;
        }
    }

    public static void register() {
        try {
            ExilePack.creditServants();
        } catch (LinkageError | RuntimeException error) {
            warn(error);
        }
    }

    private static void warn(Throwable error) {
        if (!warned) Witchery.LOGGER.warn("Raised creatures cannot join Mine and Slash teams. Check the installed API version.", error);
        warned = true;
    }
}

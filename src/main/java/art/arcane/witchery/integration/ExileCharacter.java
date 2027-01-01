package art.arcane.witchery.integration;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.config.WitcheryServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Read-only optional API. Never assign data to a guessed character if the RPG mod changes. */
public record ExileCharacter(String key, int level, boolean inPack) {
    private static final ExileCharacter LOCAL = new ExileCharacter("local", Integer.MAX_VALUE, false);
    private static final ExileCharacter UNKNOWN = new ExileCharacter("", 0, true);
    private static boolean logged;

    public boolean ready() { return !key.isEmpty(); }

    /** Mine and Slash is present. This does not depend on whether journals follow RPG characters. */
    static boolean installed() { return ModList.get().isLoaded("mmorpg"); }

    public static ExileCharacter current(ServerPlayer player) {
        if (!WitcheryServerConfig.EXILE_CHARACTERS.get() || !ModList.get().isLoaded("mmorpg")) return LOCAL;
        try {
            if (Access.API == null) return UNKNOWN;
            return Access.API.read(player);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            warn(ex);
            return UNKNOWN;
        }
    }

    private static void warn(Throwable ex) {
        if (!logged) Witchery.LOGGER.warn("Cannot resolve the Mine and Slash character. Chronicle progress paused.", ex);
        logged = true;
    }

    private record Access(Method unit, Method level, Method data, Field slots, Field current) {
        static final Access API = discover();

        static Access discover() {
            try {
                Class<?> api = Class.forName("com.robertx22.mine_and_slash.uncommon.datasaving.Load");
                Method unit = api.getMethod("Unit", Entity.class);
                Method data = api.getMethod("player", Player.class);
                Field slots = data.getReturnType().getField("characters");
                return new Access(unit, unit.getReturnType().getMethod("getLevel"), data, slots,
                        slots.getType().getField("current"));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
                warn(ex);
                return null;
            }
        }

        ExileCharacter read(ServerPlayer player) throws ReflectiveOperationException {
            Object holder = data.invoke(null, player);
            Object character = unit.invoke(null, player);
            if (holder == null || character == null) return UNKNOWN;
            Object storage = slots.get(holder);
            if (storage == null) return UNKNOWN;
            int slot = current.getInt(storage);
            int value = (int) level.invoke(character);
            return slot < 0 || value < 1 ? UNKNOWN : new ExileCharacter("slot_" + slot, value, true);
        }
    }
}

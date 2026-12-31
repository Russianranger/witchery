package art.arcane.witchery.integration;

import net.minecraft.server.level.ServerPlayer;

/** One local profile per player. The existing "local" save key keeps standalone progression intact. */
public record ExileCharacter(String key, int level, boolean inPack) {
    private static final ExileCharacter LOCAL = new ExileCharacter("local", Integer.MAX_VALUE, false);

    public boolean ready() { return !key.isEmpty(); }
    public static ExileCharacter current(ServerPlayer player) { return LOCAL; }
}

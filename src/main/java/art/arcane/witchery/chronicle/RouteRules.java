package art.arcane.witchery.chronicle;

import net.minecraft.nbt.CompoundTag;

/** A clue unlocks one extra option. It never awards a map, experience or loot. */
final class RouteRules {
    private RouteRules() {}
    static boolean credit(CompoundTag data, String run) {
        if (run == null || run.isBlank() || run.length() > 128) return false;
        var seen = data.getCompound("atlasRuns");
        for (int i = 0; i < 64; ++i) if (run.equals(seen.getString("map" + i))) return false;
        int slot = Math.floorMod(seen.getInt("next"), 64);
        seen.putString("map" + slot, run);
        seen.putInt("next", (slot + 1) % 64);
        data.put("atlasRuns", seen);
        if (data.getBoolean("routeClue")) return false;
        data.putBoolean("routeClue", true);
        return true;
    }
    static int mask(int theme, int depth, int firstRoom) {
        int mask = 1 << theme;
        for (int j = 1; j < depth; j++) mask |= 1 << ((theme + 2 * j) % 5);
        // The first chamber teaches how to cancel its secondary affix in the last.
        if (depth == 3 && firstRoom >= 1 && firstRoom <= 5 && firstRoom != theme + 1)
            mask &= ~(1 << (firstRoom - 1));
        return mask;
    }
}

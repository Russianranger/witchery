package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import com.robertx22.dungeon_realm.api.DungeonExileEvents;
import com.robertx22.dungeon_realm.api.OnMapFullyClearedEvent;
import com.robertx22.library_of_exile.events.base.EventConsumer;
import com.robertx22.mine_and_slash.uncommon.utilityclasses.WorldUtils;
import net.minecraft.server.level.ServerPlayer;

/** Loaded only on the pack branch, after all three optional mods are present. */
public final class ExileAtlas {
    private ExileAtlas() {}
    static boolean subscribed;

    static void credit(OnMapFullyClearedEvent clear, String run) {
        for (var participant : clear.players) {
            if (!(participant instanceof ServerPlayer p) || p.serverLevel() != clear.level
                    || p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            var b = Chronicle.get(p, false);
            if (b != null && b.character.inPack() && RouteRules.credit(b.data, run))
                b.notifyPlayer("Atlas • third Mirror door revealed in Expeditions");
        }
    }
    public static void register() {
        DungeonExileEvents.ON_MAP_FULLY_CLEARED.register(new EventConsumer<OnMapFullyClearedEvent>() {
            private boolean disabled;
            @Override public void accept(OnMapFullyClearedEvent clear) {
                if (disabled || clear.level == null || !clear.level.getServer().isSameThread()) return;
                try {
                    var data = WorldUtils.ifMapData(clear.level, clear.pos).orElse(null);
                    if (data == null || data.map == null) return;
                    credit(clear, data.map.uuid);
                } catch (LinkageError | RuntimeException error) {
                    disabled = true;
                    Witchery.LOGGER.warn("Atlas route clues disabled for incompatible dungeon API", error);
                }
            }
        });
        subscribed = true;
    }
}

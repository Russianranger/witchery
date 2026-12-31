package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.CreatureAlignment;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-thread only. Index active monoliths by chunk, never keep unloaded worlds alive. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class WardField {
    private WardField() {}
    private record Field(BlockPos center, int radius, long until) {}
    private static final Map<ServerLevel, Map<Long, Map<BlockPos, Field>>> INDEX = new WeakHashMap<>();

    static void power(ServerLevel level, BlockPos pos, int radius) {
        var map = INDEX.computeIfAbsent(level, unused -> new HashMap<>());
        map.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(pos), unused -> new HashMap<>())
                .put(pos, new Field(pos, radius, level.getGameTime() + 40));
    }
    static void remove(ServerLevel level, BlockPos pos) {
        var map = INDEX.get(level);
        if (map == null) return;
        long key = net.minecraft.world.level.ChunkPos.asLong(pos);
        var fields = map.get(key);
        if (fields != null) {
            fields.remove(pos);
            if (fields.isEmpty()) map.remove(key);
        }
    }
    static boolean protectedAt(ServerLevel level, BlockPos target) {
        var map = INDEX.get(level);
        if (map == null || map.isEmpty()) return false;
        int cx = target.getX() >> 4, cz = target.getZ() >> 4;
        // Maximum range is 15 blocks.
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) {
            var fields = map.get(net.minecraft.world.level.ChunkPos.asLong(x, z));
            if (fields == null) continue;
            for (var field : fields.values()) {
                var pos = field.center();
                if (field.until() > level.getGameTime() && pos.closerThan(target, field.radius())
                        && level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof Gravewatch watch
                        && watch.awake(level)) return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void spawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getResult() != Event.Result.DEFAULT
                || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Enemy)
                || INDEX.isEmpty() || CreatureAlignment.boss(event.getEntity())) return;
        if (protectedAt(level, event.getEntity().blockPosition())) event.setResult(Event.Result.DENY);
    }
}

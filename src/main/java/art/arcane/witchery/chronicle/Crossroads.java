package art.arcane.witchery.chronicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static art.arcane.witchery.chronicle.Adventures.Omen;
import static net.minecraft.world.effect.MobEffects.*;

/** Temporary, personal landmarks. Nothing places blocks, reserves land or loads another chunk. */
final class Crossroads {
    static void locate(Chronicle b) {
        var level = b.player.serverLevel();
        var origin = b.player.blockPosition();
        b.data.remove("omenSite");
        b.data.remove("omenBlessing");
        for (int attempt = 0; attempt < 16; attempt++) {
            double theta = 2.4 * attempt + b.day();
            int distance = 24 + level.random.nextInt(21);
            var column = origin.offset((int) (Math.cos(theta) * distance), 0, (int) (Math.sin(theta) * distance));
            if (!level.hasChunksAt(column.offset(-1, 0, -1), column.offset(1, 0, 1))) continue;
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(pos.getY() - origin.getY()) > 10 || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            b.data.putLong("omenSite", pos.asLong());
            b.notifyPlayer("Optional omen site • " + pos.toShortString() + " • walk into the gold sparks before finishing.");
            return;
        }
    }

    static void visit(Chronicle b) {
        if (!Adventures.running(b) || !b.data.contains("omenSite") || b.player.level().dimension() != Level.OVERWORLD
                || b.player.isCreative() || b.data.getBoolean("omenBlessing")) return;
        var level = b.player.serverLevel();
        var pos = BlockPos.of(b.data.getLong("omenSite"));
        if (!level.hasChunkAt(pos) || !pos.closerToCenterThan(b.player.position(), 64)) return;
        level.sendParticles(b.player, ParticleTypes.WAX_ON, true, pos.getX() + .5, pos.getY() + 1.0, pos.getZ() + .5,
                16, .6, 1, .6, .03);
        if (!pos.closerToCenterThan(b.player.position(), 2.5)) return;
        b.data.putBoolean("omenBlessing", true);
        var effect = switch (Omen.on(b.day())) {
            case CURSE -> DAMAGE_RESISTANCE;
            case DEN -> DAMAGE_BOOST;
            case BLIGHT -> DIG_SPEED;
            case TRAVELLER -> LUCK;
            case CAMP -> MOVEMENT_SPEED;
            case BREACH -> NIGHT_VISION;
            case RIVAL -> FIRE_RESISTANCE;
            case ECLIPSE -> ABSORPTION;
        };
        PathPerks.give(b.player, effect, 120);
        b.notifyPlayer("Omen blessing • " + effect.getDisplayName().getString() + " • finish for a Lucid Thread");
    }

    /** Within a circuit, the player can contest a second objective while fighting the champion. */
    static void sigil(NightAdversary boss, ServerLevel level, Chronicle b, BlockPos room, int theme) {
        if (room == null || theme < 0 || theme >= Adventures.ROOMS.length || boss.tickCount % 10 != 0
                || boss.getPersistentData().getBoolean("SigilBroken")) return;
        int phase = boss.tickCount % 160;
        int spot = Math.floorMod(theme + boss.tickCount / 160, 4);
        var center = Vec3.atBottomCenterOf(room.offset(spot < 2 ? 2 : 6, -2, (spot & 1) == 0 ? -2 : 2));
        if (phase == 10) b.player.displayClientMessage(Component.literal("Break the gold seal • stand inside its ring"), true);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            level.sendParticles(b.player, ParticleTypes.WAX_ON, false, center.x + 1.2 * Math.cos(angle),
                    center.y + 0.2, center.z + 1.2 * Math.sin(angle), 1, 0, 0, 0, 0);
        }
        if (b.player.onGround() && b.player.distanceToSqr(center) < 1.65) {
            int ticks = boss.getPersistentData().getInt("SigilTicks") + 10;
            boss.getPersistentData().putInt("SigilTicks", ticks);
            if (ticks < 30) return;
            boss.getPersistentData().putBoolean("SigilBroken", true);
            PathPerks.give(boss, WEAKNESS, 15);
            PathPerks.give(b.player, REGENERATION, 6);
            b.notifyPlayer("Seal broken • defeat the champion for a bonus shard");
        } else {
            boss.getPersistentData().remove("SigilTicks");
            if (phase != 150) return;
            switch (theme) {
                case 0 -> PathPerks.give(b.player, POISON, 3);
                case 1 -> OracleBrew.restore(boss, 4);
                case 2 -> b.player.setSecondsOnFire(2);
                case 3 -> PathPerks.give(b.player, MOVEMENT_SLOWDOWN, 3);
                case 4 -> PathPerks.give(boss, DAMAGE_BOOST, 4);
                default -> { }
            }
        }
    }
}

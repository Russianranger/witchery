package art.arcane.witchery.chronicle;

import art.arcane.witchery.config.WitcheryServerConfig;
import art.arcane.witchery.integration.ExileBosses;
import art.arcane.witchery.registry.WitcheryEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static art.arcane.witchery.chronicle.ChronicleRules.isNight;

/** A second opt-in, independent of the nightly task. No tickets or persistent global scheduler. */
final class Encounters {
    private Encounters() {}

    static boolean enabled(Chronicle book) {
        return book.watching() && WitcheryServerConfig.CHRONICLE_ENCOUNTERS.get()
                && book.data.getBoolean("patrols") && book.stage() >= 2 && book.character.level() >= 10;
    }

    static boolean active(Chronicle book) {
        return enabled(book) && book.player.level().dimension() == Level.OVERWORLD
                && book.player.level().getDifficulty() != Difficulty.PEACEFUL
                && book.player.level().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                && !book.player.isCreative() && !book.player.isSpectator() && book.player.isAlive()
                && isNight(book.time());
    }

    private static boolean used(Chronicle book, String key) {
        return book.data.contains(key) && book.day() <= book.data.getLong(key);
    }

    static void tick(Chronicle book) {
        if (!active(book) || used(book, "patrolDay") || Math.floorMod(book.time(), 24000) >= 22000) return;
        Faction faction = Faction.tonight(book.day());
        if (faction == null) return;
        int count = deploy(book, faction, false);
        if (count > 0) {
            book.data.putLong("patrolDay", book.day());
            book.notifyPlayer(faction.raider + " ×" + count + " • Defeat them for " + faction.title + " Sigils");
        }
    }

    private static String blocked(Chronicle book, Faction faction) {
        if (!enabled(book)) return "Enable patrols first";
        if (book.stage() < faction.seals) return "Needs " + faction.seals + " seals";
        if (book.character.level() < faction.level) return "Needs level " + faction.level;
        if (used(book, "bossDay")) return "Already summoned";
        if (!active(book)) return "Needs a hostile night";
        if (Math.floorMod(book.time(), 24000) >= 22000) return "Too close to dawn";
        var held = book.player.getOffhandItem();
        return held.is(faction.sigil()) && held.getCount() >= 2 ? null : "Hold two sigils";
    }

    static void act(Chronicle book, int index) {
        if (index == 0) {
            book.toggleWatch();
        } else if (index == 1) {
            if (canToggle(book)) book.data.putBoolean("patrols", !book.data.getBoolean("patrols"));
        } else {
            var faction = Faction.values()[index - 2];
            if (blocked(book, faction) != null) return;
            if (deploy(book, faction, true) == 0) {
                book.notifyPlayer("No clear ground nearby. Try an open field. You kept both sigils.");
            }
        }
    }

    private static boolean canToggle(Chronicle book) {
        return WitcheryServerConfig.CHRONICLE_ENCOUNTERS.get() && (book.data.getBoolean("patrols")
                || book.watching() && book.stage() >= 2 && book.character.level() >= 10);
    }

    static FieldGrimoire.Page page(Chronicle book, int index, String profile) {
        int total = 2 + Faction.values().length;
        if (index == 1) {
            var next = Faction.tonight(book.day() + (Math.floorMod(book.time(), 24000) >= 22000 ? 1 : 0));
            boolean on = book.data.getBoolean("patrols");
            String status = !WitcheryServerConfig.CHRONICLE_ENCOUNTERS.get() ? "Disabled on server"
                    : !book.watching() ? "Start watching on page 1" : !canToggle(book) ? "Two seals required"
                    : next == null ? "Quiet night" : "Expected • " + next.raider;
            return new FieldGrimoire.Page(2, index, total, profile, "Hostile patrols", status,
                    "Invite one group per night in the Overworld. Stay outside. Collect sigils for the summons on pages 3–5. Stop patrols to dismiss foes.",
                    on ? "Stop patrols" : "Invite patrols", Math.min(2, book.stage()), 2, canToggle(book), false);
        }
        var faction = Faction.values()[index - 2];
        var reason = blocked(book, faction);
        return new FieldGrimoire.Page(2, index, total, profile, faction.champion,
                faction.seals + " seals" + (book.character.inPack() ? " • Lv " + faction.level : "") + " • Overworld",
                "Hold two " + faction.title + " Sigils in your off hand. Fight for up to four minutes. One summons per night across all three bosses. Dawn ends the fight.",
                reason == null ? "Spend two sigils" : reason, Math.min(faction.seals, book.stage()), faction.seals,
                reason == null, false);
    }

    private static int deploy(Chronicle book, Faction faction, boolean boss) {
        ServerLevel level = book.player.serverLevel();
        int count = 0;
        double angle = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 18 && count < (boss ? 1 : faction.size); i++, angle += 2.4) {
            int radius = 10 + level.random.nextInt(9);
            BlockPos column = book.player.blockPosition().offset((int) Math.round(Math.cos(angle) * radius), 0,
                    (int) Math.round(Math.sin(angle) * radius));
            if (!level.hasChunksAt(column.offset(-2, 0, -2), column.offset(2, 0, 2))) continue;
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(pos.getY() - column.getY()) > 6 || !level.getWorldBorder().isWithinBounds(pos)) continue;
            var foe = boss ? summonAt(book, faction, pos) : spawnAt(book, faction, false, pos);
            if (foe != null) count++;
        }
        return count;
    }

    static NightAdversary summonAt(Chronicle book, Faction faction, BlockPos pos) {
        if (blocked(book, faction) != null) return null;
        var offering = book.player.getOffhandItem();
        var foe = spawnAt(book, faction, true, pos);
        if (foe != null) {
            book.data.putLong("bossDay", book.day());
            offering.shrink(2);
            book.notifyPlayer(faction.champion + " answers the challenge!");
        }
        return foe;
    }

    static NightAdversary spawnAt(Chronicle book, Faction faction, boolean boss, BlockPos pos) {
        var level = book.player.serverLevel();
        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return null;
        var foe = WitcheryEntities.NIGHT_ADVERSARY.get().create(level);
        if (foe == null) return null;
        foe.setPos(Vec3.atBottomCenterOf(pos));
        if (!level.noCollision(foe) || !level.isUnobstructed(foe)) return null;
        foe.challenge(book, faction, boss);
        if (!level.addFreshEntity(foe)) return null;
        if (boss) ExileBosses.match(foe, book.player, faction.level);
        return foe;
    }
}

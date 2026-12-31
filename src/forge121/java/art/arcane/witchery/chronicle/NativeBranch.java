// Derived from standalone. Refresh with python3 tools/port_talents.py after a merge.
package art.arcane.witchery.chronicle;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import static art.arcane.witchery.chronicle.NativeArt.*;
import art.arcane.witchery.chronicle.ChronicleRules.Path;

enum NativeBranch {
    HERBALIST(Path.HEDGE, "Herbalist", "Regenerate health", MobEffects.REGENERATION, "hunger", MobEffects.HUNGER,
            SUN_DEW, GATHERER),
    BRIAR(Path.HEDGE, "Briar Ward", "Resist damage", MobEffects.DAMAGE_RESISTANCE, "slowness", MobEffects.MOVEMENT_SLOWDOWN,
            BRAMBLE, ROOTS),
    TRACKER(Path.HUNTER, "Tracker", "Move faster", MobEffects.MOVEMENT_SPEED, "glowing", MobEffects.GLOWING,
            SNARE, LANTERN),
    SENTINEL(Path.HUNTER, "Sentinel", "Gain absorption hearts", MobEffects.ABSORPTION, "mining fatigue", MobEffects.DIG_SLOWDOWN,
            BASTION, GATE),
    BAT(Path.VAMPIRE, "Bat Veil", "Leap higher", MobEffects.JUMP, "weakness", MobEffects.WEAKNESS,
            GLIDE, DUSK),
    FEAST(Path.VAMPIRE, "Red Feast", "Regenerate health", MobEffects.REGENERATION, "slowness", MobEffects.MOVEMENT_SLOWDOWN,
            CHALICE, FANG),
    ALPHA(Path.WOLF, "Pack Leader", "Gain absorption hearts", MobEffects.ABSORPTION, "glowing", MobEffects.GLOWING,
            HOWL, DEN),
    STALKER(Path.WOLF, "Lone Stalker", "Gain night vision", MobEffects.NIGHT_VISION, "hunger", MobEffects.HUNGER,
            POUNCE, SILENCE),
    MARROW(Path.NECROMANCER, "Marrow Guard", "Resist damage", MobEffects.DAMAGE_RESISTANCE, "weakness", MobEffects.WEAKNESS,
            OSSUARY, PURIFY),
    WRAITH(Path.NECROMANCER, "Wraith", "Become invisible", MobEffects.INVISIBILITY, "mining fatigue", MobEffects.DIG_SLOWDOWN,
            HAUNT, WISP),
    FORGE(Path.DEMONOLOGIST, "Hellsmith", "Gain haste", MobEffects.DIG_SPEED, "glowing", MobEffects.GLOWING,
            PLATE, HAMMER),
    CINDER(Path.DEMONOLOGIST, "Cinder Pact", "Move faster", MobEffects.MOVEMENT_SPEED, "hunger", MobEffects.HUNGER,
            UPDRAFT, COAL),
    MIST(Path.DREAMER, "Mist Walker", "Breathe underwater", MobEffects.WATER_BREATHING, "weakness", MobEffects.WEAKNESS,
            TIDE, THREAD),
    ORACLE(Path.DREAMER, "Oracle", "Regenerate health", MobEffects.REGENERATION, "glowing", MobEffects.GLOWING,
            SIGHT, DAWN);
    final Path path;
    final String title, boon, cost;
    final Holder<MobEffect> benefit, drawback;
    final NativeArt left, right;

    NativeBranch(Path path, String title, String boon, Holder<MobEffect> benefit, String cost,
                 Holder<MobEffect> drawback, NativeArt left, NativeArt right) {
        this.path = path;
        this.title = title;
        this.boon = boon;
        this.cost = cost;
        this.benefit = benefit;
        this.drawback = drawback;
        this.left = left;
        this.right = right;
    }

    static NativeBranch side(Path path, boolean right) {
        for (var branch : values()) {
            if (branch.path != path) continue;
            if (!right) return branch;
            right = false;
        }
        throw new IllegalArgumentException("Incomplete path " + path);
    }
}

package art.arcane.witchery.chronicle;

import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

import java.util.Locale;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.PathArt.*;

/** Branches are saved by name, separately for each study. A drawback is paid at cast time. */
final class Specializations {
    private Specializations() {}

    enum Branch {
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
        final MobEffect benefit, drawback;
        final PathArt left, right;

        Branch(Path path, String title, String boon, MobEffect benefit, String cost, MobEffect drawback,
               PathArt left, PathArt right) {
            this.path = path;
            this.title = title;
            this.boon = boon;
            this.benefit = benefit;
            this.cost = cost;
            this.drawback = drawback;
            this.left = left;
            this.right = right;
        }

        String perk() {
            return switch (this) {
                case HERBALIST -> "Timed boons in Witchery brew bottles you drink last 25% longer, up to 60s extra.";
                case BRIAR -> "Timed harmful splash brews on hostile mobs last 25% longer, up to 10s extra.";
                case TRACKER -> "Witchery bolts mark hostile mobs with Glowing for 8s.";
                case SENTINEL -> "Witchery bolts weaken hostile mobs for 6s.";
                case BAT -> "Gaining blood below capacity grants 6s of invisibility. Once per 20s.";
                case FEAST -> "Gaining blood below capacity heals one heart. Once per 20s.";
                case ALPHA -> "Shifted kills heal your pet wolves within 14 blocks by two hearts. Once per 15s.";
                case STALKER -> "Shifted kills grant 8s of speed. Once per 15s.";
                case MARROW -> "Your rally also gives bound undead 20s of resistance.";
                case WRAITH -> "Rally grants undead 20s of speed. Shadow strikes recover in 3s instead of 4s.";
                case FORGE -> "A signed imp ownership contract costs 20 XP levels instead of 25.";
                case CINDER -> "Your own imp can cast a signed spell after 120s instead of 180s.";
                case MIST -> "Launch a Mystic Branch projectile for 8s of slow falling. Once per 12s.";
                case ORACLE -> "Recover one infusion charge per four spent launching Mystic Branch projectiles.";
            };
        }

        static Branch forPath(Path path, int index) {
            for (Branch branch : values()) if (branch.path == path && index-- == 0) return branch;
            throw new IllegalArgumentException("No branch for " + path);
        }
    }

    enum Vow {
        SOLITUDE("Solitary Flame", "Branch boon lasts 20s instead of 12s. Drawback lasts 10s instead of 6s."),
        KINSHIP("Keeper’s Pact", "Recover 15s sooner with a familiar within 16 blocks, 10s later without.");

        final String title, text;
        Vow(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }

    enum Mastery {
        TWIN("Twin Art", "Cast both branch techniques together and keep both of their Witchery perks."),
        LIVING("Living Art", "Your training deed also triggers your chosen technique once per 30s.");

        final String title, text;
        Mastery(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }

    private static final String[] KEYS = {"branch", "vow", "art", "mastery"};

    static String tier(int rank) {
        return switch (rank) {
            case 3 -> "branch";
            case 4 -> "vow";
            case 5 -> "technique";
            case 6 -> "mastery";
            default -> throw new IllegalArgumentException("No choice at rank " + rank);
        };
    }

    private static String key(Path path, int rank) { return KEYS[rank - 3] + "_" + path.name(); }

    private static <E extends Enum<E>> E saved(Chronicle book, Path path, int rank, E[] values) {
        String name = book.data.getString(key(path, rank));
        for (E value : values) if (value.name().equals(name)) return value;
        return null;
    }

    private static Branch savedBranch(Chronicle book, Path path) {
        Branch branch = saved(book, path, 3, Branch.values());
        return branch != null && branch.path == path ? branch : null;
    }

    /** Credit already-earned ranks once per RPG slot, including inactive studies. */
    static void upgrade(Chronicle book) {
        for (Path path : Path.values()) {
            int training = book.training(path);
            if (training < path.threshold(2) || savedBranch(book, path) == null) continue;
            boolean sworn = training >= path.threshold(3) && saved(book, path, 4, Vow.values()) != null;
            book.data.putInt("study_" + path.name(), Math.max(training, path.threshold(sworn ? 4 : 3)));
            award(book, path, 3);
            if (sworn) award(book, path, 4);
        }
        book.data.putBoolean("sixRanks", true);
    }

    private static void award(Chronicle book, Path path, int rank) {
        book.award("paths/" + path.name().toLowerCase(Locale.ROOT) + "_" + KEYS[rank - 3]);
    }

    record Training(int rank, Branch branch, Vow vow, PathArt art, Mastery mastery) {
        boolean knows(PathArt technique) {
            return art == technique || mastery == Mastery.TWIN && branch != null
                    && (branch.left == technique || branch.right == technique);
        }

        int next() { return branch == null ? 3 : vow == null ? 4 : art == null ? 5 : mastery == null ? 6 : 7; }

        boolean canChoose(int tier) { return tier >= 3 && tier <= MAX_RANK && rank >= tier && next() == tier; }

        // Bind clicks to the displayed build. A delayed choice after retraining must not buy another art.
        String context() { return branch + "/" + vow + "/" + art + "/" + mastery; }
    }

    static Training training(Chronicle book, Path path) {
        int rank = path.rank(book.training(path));
        Branch branch = rank >= 3 ? savedBranch(book, path) : null;
        Vow vow = rank >= 4 && branch != null ? saved(book, path, 4, Vow.values()) : null;
        PathArt art = rank >= 5 && vow != null ? saved(book, path, 5, PathArt.values()) : null;
        if (art != null && art != branch.left && art != branch.right) art = null;
        Mastery mastery = rank >= 6 && art != null ? saved(book, path, 6, Mastery.values()) : null;
        return new Training(rank, branch, vow, art, mastery);
    }

    static void select(Chronicle book, int rank, int side) {
        Path path = book.active();
        Training build = training(book, path);
        if (side < 0 || side > 1 || !book.available(path) || !build.canChoose(rank)) return;
        Enum<?> choice = switch (rank) {
            case 3 -> Branch.forPath(path, side);
            case 4 -> Vow.values()[side];
            case 5 -> side == 0 ? build.branch.left : build.branch.right;
            case 6 -> Mastery.values()[side];
            default -> throw new IllegalArgumentException("No choice at rank " + rank);
        };
        book.data.putString(key(path, rank), choice.name());
        for (int later = rank + 1; later <= MAX_RANK; later++) book.data.remove(key(path, later));
        award(book, path, rank);
    }

    static boolean canReset(Chronicle book) {
        var path = book.active();
        return book.available(path) && training(book, path).branch != null
                && book.player.getOffhandItem().is(Items.AMETHYST_SHARD);
    }

    static void reset(Chronicle book) {
        if (!canReset(book)) return;
        book.player.getOffhandItem().shrink(1);
        for (int rank = 3; rank <= MAX_RANK; rank++) book.data.remove(key(book.active(), rank));
    }

    static int recovery(Chronicle book) {
        if (training(book, book.active()).vow != Vow.KINSHIP) return 0;
        return FamiliarBinding.nearby(book.player) != null ? -300 : 200;
    }

    static void apply(Chronicle book) {
        var build = training(book, book.active());
        if (build.branch == null) return;
        boolean solitary = build.vow == Vow.SOLITUDE;
        ExileEffects.add(book.player, new MobEffectInstance(build.branch.benefit, solitary ? 400 : 240, 0));
        ExileEffects.add(book.player, new MobEffectInstance(build.branch.drawback, solitary ? 200 : 120, 0));
        if (build.art != null) build.art.invoke(book.player);
        if (build.mastery == Mastery.TWIN) {
            (build.art == build.branch.left ? build.branch.right : build.branch.left).invoke(book.player);
        }
    }

    /** Only called for a matching training deed. The timer survives retraining and changing paths. */
    static void onTraining(Chronicle book) {
        if (book.remaining("artAfter") > 0) return;
        var build = training(book, book.active());
        if (build.mastery != Mastery.LIVING) return;
        book.data.putLong("artAfter", book.clock() + 600);
        build.art.invoke(book.player);
        book.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Living Art • " + build.art.title), true);
    }
}

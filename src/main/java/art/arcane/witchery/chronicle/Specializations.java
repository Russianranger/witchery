package art.arcane.witchery.chronicle;

import art.arcane.witchery.familiar.FamiliarBinding;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

import static art.arcane.witchery.chronicle.ChronicleRules.*;

/** Branches are saved by name, separately for each study. A drawback is paid at cast time. */
final class Specializations {
    private Specializations() {}

    enum Branch {
        HERBALIST(Path.HEDGE, "Herbalist", "Regenerate health", MobEffects.REGENERATION, "hunger", MobEffects.HUNGER),
        BRIAR(Path.HEDGE, "Briar Ward", "Resist damage", MobEffects.DAMAGE_RESISTANCE, "slowness", MobEffects.MOVEMENT_SLOWDOWN),
        TRACKER(Path.HUNTER, "Tracker", "Move faster", MobEffects.MOVEMENT_SPEED, "glowing", MobEffects.GLOWING),
        SENTINEL(Path.HUNTER, "Sentinel", "Gain absorption hearts", MobEffects.ABSORPTION, "mining fatigue", MobEffects.DIG_SLOWDOWN),
        BAT(Path.VAMPIRE, "Bat Veil", "Leap higher", MobEffects.JUMP, "weakness", MobEffects.WEAKNESS),
        FEAST(Path.VAMPIRE, "Red Feast", "Regenerate health", MobEffects.REGENERATION, "slowness", MobEffects.MOVEMENT_SLOWDOWN),
        ALPHA(Path.WOLF, "Pack Leader", "Gain absorption hearts", MobEffects.ABSORPTION, "glowing", MobEffects.GLOWING),
        STALKER(Path.WOLF, "Lone Stalker", "Gain night vision", MobEffects.NIGHT_VISION, "hunger", MobEffects.HUNGER),
        MARROW(Path.NECROMANCER, "Marrow Guard", "Resist damage", MobEffects.DAMAGE_RESISTANCE, "weakness", MobEffects.WEAKNESS),
        WRAITH(Path.NECROMANCER, "Wraith", "Become invisible", MobEffects.INVISIBILITY, "mining fatigue", MobEffects.DIG_SLOWDOWN),
        FORGE(Path.DEMONOLOGIST, "Hellsmith", "Gain haste", MobEffects.DIG_SPEED, "glowing", MobEffects.GLOWING),
        CINDER(Path.DEMONOLOGIST, "Cinder Pact", "Move faster", MobEffects.MOVEMENT_SPEED, "hunger", MobEffects.HUNGER),
        MIST(Path.DREAMER, "Mist Walker", "Breathe underwater", MobEffects.WATER_BREATHING, "weakness", MobEffects.WEAKNESS),
        ORACLE(Path.DREAMER, "Oracle", "Regenerate health", MobEffects.REGENERATION, "glowing", MobEffects.GLOWING);

        final Path path;
        final String title, boon, cost;
        final MobEffect benefit, drawback;

        Branch(Path path, String title, String boon, MobEffect benefit, String cost, MobEffect drawback) {
            this.path = path;
            this.title = title;
            this.boon = boon;
            this.benefit = benefit;
            this.cost = cost;
            this.drawback = drawback;
        }

        static Branch forPath(Path path, int index) {
            for (Branch branch : values()) if (branch.path == path && index-- == 0) return branch;
            throw new IllegalArgumentException("No branch for " + path);
        }
    }

    enum Vow {
        SOLITUDE("Solitary Flame", "Branch gifts last 8s longer. Your drawback lasts 4s longer."),
        KINSHIP("Keeper’s Pact", "Recover 15s sooner with a bound familiar nearby. Recover 10s later without one.");

        final String title, text;
        Vow(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }

    private static String key(Chronicle book, String kind) { return kind + "_" + book.active().name(); }
    private static int rank(Chronicle book) { return book.active().rank(book.training(book.active())); }

    static Branch branch(Chronicle book) {
        if (rank(book) < 2) return null;
        String name = book.data.getString(key(book, "branch"));
        for (var branch : Branch.values()) if (branch.path == book.active() && branch.name().equals(name)) return branch;
        return null;
    }

    static Vow vow(Chronicle book) {
        if (rank(book) < 3 || branch(book) == null) return null;
        String name = book.data.getString(key(book, "vow"));
        for (var vow : Vow.values()) if (vow.name().equals(name)) return vow;
        return null;
    }

    static boolean eligible(Chronicle book, int index) {
        if (!book.available(book.active()) || index < 0 || index >= 5) return false;
        if (index == 4) return branch(book) != null && book.player.getOffhandItem().is(Items.AMETHYST_SHARD);
        if (index < 2) return rank(book) >= 2 && branch(book) == null;
        return rank(book) == 3 && branch(book) != null && vow(book) == null;
    }

    static void select(Chronicle book, int index) {
        if (!eligible(book, index)) return;
        if (index == 4) {
            book.player.getOffhandItem().shrink(1);
            book.data.remove(key(book, "branch"));
            book.data.remove(key(book, "vow"));
        } else if (index < 2) {
            book.data.putString(key(book, "branch"), Branch.forPath(book.active(), index).name());
        } else {
            book.data.putString(key(book, "vow"), Vow.values()[index - 2].name());
        }
    }

    static FieldGrimoire.Page page(Chronicle book, int index, String profile) {
        var path = book.active();
        boolean enabled = eligible(book, index);
        String title, description, action;
        if (index == 4) {
            title = "Release your vows";
            description = "Hold one amethyst shard in your off hand. Spend it to clear this path’s branch and vow. Keep your rank, other studies and current cooldown.";
            action = enabled ? "Spend shard to reset" : "Shard + branch needed";
        } else if (index < 2) {
            var choice = Branch.forPath(path, index);
            title = choice.title;
            description = choice.boon + " for 12s when you cast your path gift. Also suffer " + choice.cost
                    + " for 6s. Choose one branch at rank 2. Page 5 resets both choices.";
            action = branch(book) == choice ? "Chosen" : branch(book) != null ? "Other branch chosen"
                    : enabled ? "Choose " + choice.title : "Needs rank 2";
        } else {
            var choice = Vow.values()[index - 2];
            title = choice.title;
            description = choice.text + " Choose one vow at rank 3 after choosing a branch.";
            action = vow(book) == choice ? "Sworn" : vow(book) != null ? "Other vow sworn"
                    : enabled ? "Swear vow" : "Rank 3 + branch";
        }
        if (!book.available(path)) action = "Path unavailable";
        return new FieldGrimoire.Page(4, index, 5, profile + " • " + path.title, title, path.title + " • Rank " + rank(book),
                description, action, rank(book), 3, enabled, false);
    }

    static int recovery(Chronicle book) {
        if (vow(book) != Vow.KINSHIP) return 0;
        return FamiliarBinding.nearby(book.player) != null ? -300 : 200;
    }

    static void apply(Chronicle book) {
        var choice = branch(book);
        if (choice == null) return;
        boolean solitary = vow(book) == Vow.SOLITUDE;
        book.player.addEffect(new MobEffectInstance(choice.benefit, solitary ? 400 : 240, 0));
        book.player.addEffect(new MobEffectInstance(choice.drawback, solitary ? 200 : 120, 0));
    }
}

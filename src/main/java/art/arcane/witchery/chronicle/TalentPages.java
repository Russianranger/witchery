package art.arcane.witchery.chronicle;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.FieldGrimoire.*;
import static art.arcane.witchery.chronicle.Specializations.*;

/** One page per rank, a paid reset and a reference page for linked perks. The two options are always visible together. */
final class TalentPages {
    private TalentPages() {}
    static final int COUNT = MAX_RANK + 2;

    static Page page(Chronicle book, int index, String profile) {
        Path path = book.active();
        Training build = training(book, path);
        int rank = build.rank(), step = index + 1;
        int xp = book.training(path), goal = path.threshold(Math.min(rank + 1, MAX_RANK));
        boolean available = book.available(path);
        String header = path.title + " • Rank " + rank + " / " + MAX_RANK;
        String progress = rank == MAX_RANK ? "Fully trained" : xp + " / " + goal + " deeds";
        String context = path.name() + "/" + build.context();
        if (step == COUNT) {
            Branch left = Branch.forPath(path, 0), right = Branch.forPath(path, 1), chosen = build.branch();
            String info = chosen == null
                    ? left.title + " • " + left.perk() + "\n" + right.title + " • " + right.perk()
                    : chosen.perk() + "\n" + chosen.left.title + " • " + chosen.left.perk()
                        + "\n" + chosen.right.title + " • " + chosen.right.perk();
            String title = chosen == null ? "Branch perks • Preview" : chosen.title + " • R3 and R5 perks";
            return new Page(4, index, COUNT, profile, header, title, info, progress, xp, goal, false, false);
        }
        if (index == MAX_RANK) {
            boolean canPay = canReset(book);
            String action = !available ? "Path unavailable" : build.branch() == null ? "No branch chosen"
                    : canPay ? "Spend shard to reset" : "Hold shard offhand";
            return new Page(4, index, COUNT, profile, header, "Retrain this path",
                    "Hold an amethyst shard in your off hand. Spend one to clear the branch, vow, technique and mastery of this path. Keep your training, other paths and cooldowns.",
                    action, xp, goal, canPay, false, new Choices(context, "", "", "", "", -1));
        }
        if (step <= 2) {
            String text = step == 1
                    ? path.gift + "\n" + path.task + " while studying. Sneak and use the grimoire to cast."
                    : path.practice() + "\n" + path.task + ". At " + path.threshold(3) + " total, choose a branch on R3.";
            String state = !available ? "Path unavailable" : rank >= step ? "Learned" : path.threshold(step) + " deeds needed";
            return new Page(4, index, COUNT, profile, header, (step == 1 ? "Path gift" : "Practice") + " • " + state,
                    text, progress, xp, goal, false, false);
        }
        boolean enabled = available && build.canChoose(step);
        Choices choices = options(path, build, step, context);
        String state;
        if (!available) state = "Path unavailable";
        else if (choices.selected() >= 0) state = "Chosen • " + choices.label(choices.selected());
        else if (build.next() < step) state = "Choose your " + tier(build.next()) + " first";
        else if (rank < step) state = "Needs " + path.threshold(step) + " total deeds";
        else state = step == 3 || step == 5 ? "Choose one • Craft shows perks" : "Choose one";
        return new Page(4, index, COUNT, profile, header, "R" + step + " " + tier(step) + " • " + state,
                "", progress, xp, goal, enabled, false, choices);
    }

    private static Choices options(Path path, Training build, int rank, String context) {
        Branch a = Branch.forPath(path, 0), b = Branch.forPath(path, 1);
        return switch (rank) {
            case 3 -> new Choices(context, a.title, boon(a), b.title, boon(b), selected(build.branch(), a));
            case 4 -> new Choices(context, Vow.SOLITUDE.title, Vow.SOLITUDE.text, Vow.KINSHIP.title, Vow.KINSHIP.text,
                    selected(build.vow(), Vow.SOLITUDE));
            case 5 -> {
                var branch = build.branch();
                if (branch == null) yield new Choices(context, a.title, preview(a), b.title, preview(b), -1);
                yield new Choices(context, branch.left.title, branch.left.text, branch.right.title, branch.right.text,
                        selected(build.art(), branch.left));
            }
            case 6 -> new Choices(context, Mastery.TWIN.title, Mastery.TWIN.text, Mastery.LIVING.title, Mastery.LIVING.text,
                    selected(build.mastery(), Mastery.TWIN));
            default -> throw new IllegalArgumentException("No choices at " + rank);
        };
    }

    private static int selected(Enum<?> current, Enum<?> left) { return current == null ? -1 : current == left ? 0 : 1; }
    private static String boon(Branch b) { return b.boon + " for 12s. Suffer " + b.cost + " for 6s."; }
    private static String preview(Branch b) { return "Opens " + b.left.title + " or " + b.right.title + "."; }

    static void act(Chronicle book, Page page, String command) {
        if (page.index() == MAX_RANK && page.command(-1).equals(command)) reset(book);
        else if (page.paired()) {
            for (int side = 0; side < 2; side++) {
                if (page.command(side).equals(command)) select(book, page.index() + 1, side);
            }
        }
    }
}

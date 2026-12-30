package art.arcane.witchery.chronicle;

import art.arcane.witchery.item.GuideBookPages.Page;
import net.minecraft.network.chat.Component;

import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.Specializations.*;

/** Read-only reference. Build the route pages from the same definitions as the live grimoire. */
public final class PathGuide {
    private PathGuide() {}

    public static void append(List<Page> pages) {
        pages.add(page("The fourth rank", "Choose one vow after your branch. It affects every path cast in that study.",
                Vow.SOLITUDE.title + " • " + Vow.SOLITUDE.text,
                Vow.KINSHIP.title + " • " + Vow.KINSHIP.text));
        pages.add(page("The fifth rank", "Choose one technique from your branch. It fires on a path cast. The vow changes only the base branch boon or recovery.",
                "Techniques that hinder foes reach up to six hostile mobs within eight blocks. They spare bosses, tame animals and allies."));
        pages.add(page("The sixth rank", Mastery.TWIN.title + " • " + Mastery.TWIN.text,
                Mastery.LIVING.title + " • " + Mastery.LIVING.text,
                "Living Art works at full training. Its timer follows the character across all studies."));
        for (Path path : Path.values()) {
            var left = Branch.forPath(path, 0);
            var right = Branch.forPath(path, 1);
            StringBuilder steps = new StringBuilder();
            for (int i = 2; i <= MAX_RANK; i++) {
                if (i > 2) steps.append(" / ");
                steps.append(path.threshold(i));
            }
            String advice = switch (path) {
                case HEDGE -> "Only timed potion effects from bottled cauldron brews qualify. No lingering clouds, taglocks or rituals.";
                case HUNTER -> "Use a Witchery handbow with bolts. Branch perks require successful hits against hostile mobs.";
                case VAMPIRE -> "First become a vampire. Gaining blood at full capacity gives no credit or perks.";
                case WOLF -> "Become a werewolf. Shift and defeat hostiles. Kill perks use one 15s timer.";
                case NECROMANCER -> "Raise undead by brew or cauldron, or bind spirits in a Spectral Stone and release them. Aim a Necromantic Stone at a foe. Rally helps up to two undead at R1, then one more per rank to five. For Shadow, keep sight of a foe within 24 blocks, also visible within 10 blocks of a minion.";
                case DEMONOLOGIST -> "Trade with a demon or bind an imp using a signed contract. Give your imp shiny gifts to reach 20 affection. A powered imp refuses spells. Completing a trade, signing ownership or casting a contract with your imp counts as one study deed.";
                case DREAMER -> "Return from the Dream once before training. Draw projectile symbols with a Mystic Branch. You must pay full infusion cost before any refund.";
            };
            pages.add(page(path.title, "RPG level " + path.level + " in Craft to Exile 2. " + path.task + ".",
                    "Total deeds for ranks 2 to 6\n" + steps,
                    "R1 • " + path.gift, "R2 • " + path.practice(),
                    "R3 • " + left.title + " or " + right.title + ". Read the next two pages before choosing.", advice));
            pages.add(branch(left));
            pages.add(branch(right));
        }
    }

    private static Page branch(Branch branch) {
        return page(branch.title, branch.path.title + " • Rank 3",
                branch.boon + " for 12s. Suffer " + branch.cost + " for 6s.",
                "Witchery perk • " + branch.perk(),
                "At rank 5 choose one", branch.left.title + " • " + branch.left.text, branch.left.perk(),
                branch.right.title + " • " + branch.right.text, branch.right.perk());
    }

    private static Page page(String title, String... lines) {
        return new Page(Component.literal(title), java.util.Arrays.stream(lines).<Component>map(Component::literal).toList());
    }
}

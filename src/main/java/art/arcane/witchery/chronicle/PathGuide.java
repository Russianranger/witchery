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
            pages.add(page(path.title, "RPG level " + path.level + " in Craft to Exile 2. " + path.task + ".",
                    "Total deeds for ranks 2 to 6\n" + steps,
                    "R1 • " + path.gift, "R2 • " + path.practice(),
                    "R3 • " + left.title + " or " + right.title + ". Read the next two pages before choosing."));
            pages.add(branch(left));
            pages.add(branch(right));
        }
    }

    private static Page branch(Branch branch) {
        return page(branch.title, branch.path.title + " • Rank 3",
                branch.boon + " for 12s. Suffer " + branch.cost + " for 6s.",
                "At rank 5 choose one", branch.left.title + " • " + branch.left.text,
                branch.right.title + " • " + branch.right.text);
    }

    private static Page page(String title, String... lines) {
        return new Page(Component.literal(title), java.util.Arrays.stream(lines).<Component>map(Component::literal).toList());
    }
}

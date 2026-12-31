"""Adapt the standalone spell bodies and branch associations for the Forge 52 item and effect APIs."""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[1]
package = Path("art/arcane/witchery/chronicle")
old = root / "src/main/java" / package
new = root / "src/forge121/java" / package


def write(name, source):
    path = new / (name + ".java")
    source = "// Derived from standalone. Refresh with python3 tools/port_talents.py after a merge.\n" + source
    if "--check" in sys.argv:
        if not path.is_file() or path.read_text() != source:
            raise SystemExit("Outdated " + name + ". Run python3 tools/port_talents.py")
    else:
        path.write_text(source)


spells = (old / "PathArt.java").read_text()
spells = spells[:spells.index("    String perk()")] + spells[spells.index("    void invoke("):]
spells = spells.replace("import art.arcane.witchery.familiar.FamiliarBinding;", "import net.minecraft.core.Holder;")
spells = spells.replace("FamiliarBinding.nearby(player)", "NativeJournal.companion(player)")
spells = spells.replace("PathArt", "NativeArt").replace("MobEffect ", "Holder<MobEffect> ")
spells = spells.replace("PathPerks.hostile(player, mob)",
    "NativeHost.foe(mob)\n                        && !mob.isAlliedTo(player) && player.hasLineOfSight(mob)")
if len(re.findall(r'^    [A-Z_]+[(]"', spells, re.M)) != 28:
    raise SystemExit("Review the technique count")
write("NativeArt", spells)

tree = (old / "Specializations.java").read_text()
branch = tree[tree.index("        HERBALIST("):tree.index("        final Path path;")].strip()
if branch.count("Path.") != 14:
    raise SystemExit("Review the branch count")
write("NativeBranch", """package art.arcane.witchery.chronicle;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import static art.arcane.witchery.chronicle.NativeArt.*;
import art.arcane.witchery.chronicle.ChronicleRules.Path;

enum NativeBranch {
    """ + branch.replace("\n        ", "\n    ") + """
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
""")

"""Verify shared source, legacy journal coverage and port resources across three sibling checkouts."""
import argparse
import check_content
import json
import re
from pathlib import Path

JAVA = Path("src/main/java/art/arcane/witchery/chronicle")
DATA = Path("src/main/resources/data/witchery/ledger/goals.json")

def check(pack, standalone, native):
    for edition in (pack, standalone):
        check_content.checkout(edition)
    for file in sorted((pack / JAVA).glob("*.java")):
        if file.name in {"ExileAtlas.java", "PathGuide.java"}:
            continue
        relative = file.relative_to(pack)
        for edition in (standalone, native):
            if file.read_text() != (edition / relative).read_text():
                raise ValueError(f"Shared class diverged in {edition}: {relative}")
    for edition in (standalone, native):
        if (edition / JAVA / "ExileAtlas.java").exists():
            raise ValueError(f"Dungeon Realm listener leaked into {edition}")
        if (edition / DATA).read_bytes() != (pack / DATA).read_bytes():
            raise ValueError(f"Journal diverged in {edition}")
    goals = json.loads((pack / DATA).read_text())
    keys = {g["key"] for g in goals}
    mastery = {f"mastery_{school}_{task}" for school in
               "HEDGE HUNTER VAMPIRE WOLF NECROMANCER DEMONOLOGIST DREAMER".split()
               for task in ("core", "tip", "oath", "trial", "master")}
    if {key for key in keys if key.startswith("mastery_")} != mastery:
        raise ValueError("Incomplete mastery journal")
    pages = [[g for g in goals if (g["key"] in mastery) == m] for m in (True, False)]
    if len(keys) != len(goals) or any(len(page) + len({g["chapter"] for g in page}) > 256 for page in pages):
        raise ValueError("Duplicate journal key or too many entries for a single ledger page")
    expected = {key for f in (pack / JAVA).glob("*.java")
                for key in re.findall(r'\bmark\((?:[^,\n]+, )?"(\w+)"\)', f.read_text())}
    for enum, prefix, src in [("Task", "job", "ClanWork"), ("Court", "friend", "Adventures"), ("Omen", "win", "Adventures")]:
        body = (pack / JAVA / (src + ".java")).read_text().split("enum " + enum + " {")[1].split(";")[0]
        expected.update(prefix + k for k in re.findall(r"\b([A-Z_]+)\(", body))
    if expected - keys:
        raise ValueError(f"Untracked awards: {sorted(expected - keys)}")
    res = native / "src/forge121/resources"
    recipes = list((res / "data/witchery/recipe").glob("*.json"))
    for recipe in recipes:
        if json.loads(recipe.read_text())["result"]["id"] != "witchery:" + recipe.stem:
            raise ValueError(recipe)
    stations = {p.stem for p in (res / "assets/witchery/blockstates").glob("*.json")}
    drops = {p.stem for p in (res / "data/witchery/loot_table/blocks").glob("*.json")}
    if len(recipes) < 60 or len(stations) < 8 or stations != drops:
        raise ValueError("Missing native recipes, stations or block drops")
    import subprocess
    import sys
    subprocess.run([sys.executable, str(native / "tools/port_talents.py"), "--check"], check=True)
    print(f"Shared Chronicle classes, {len(keys)} notes and {len(recipes)} native recipes validated.")
    print("This checks source alignment. Build and run the GameTests on each target separately.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("pack", "standalone", "native"):
        parser.add_argument(key, type=Path)
    args = parser.parse_args()
    check(args.pack, args.standalone, args.native)

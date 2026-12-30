"""Rebuild the optional Seven Paths chapter and its server-awarded advancement tasks."""

import argparse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CHAPTER = ROOT / "pack/cte2-2.1.4/config/ftbquests/quests/chapters/witchery_paths.snbt"
ADVANCEMENTS = ROOT / "src/main/resources/data/witchery/advancements/chronicle/paths"

# Fixed row IDs are part of FTB saves. Changing the display order must not change them.
PATHS = (
    (0, "hedge", "Hedge Witch", 1, "wheat", "Break ripe witch crops by hand", 5, "Herbalist", "Briar Ward"),
    (1, "hunter", "Witch Hunter", 10, "crossbow", "Defeat hostile creatures", 5, "Tracker", "Sentinel"),
    (2, "vampire", "Vampire", 20, "redstone", "Drink blood below capacity", 3, "Bat Veil", "Red Feast"),
    (3, "wolf", "Werewolf", 20, "bone", "Defeat hostiles while shifted", 3, "Pack Leader", "Lone Stalker"),
    (4, "necromancer", "Necromancer", 30, "skeleton_skull", "Defeat hostile undead or let your nearby bound undead finish hostile mobs", 3, "Marrow Guard", "Wraith"),
    (5, "demonologist", "Demonologist", 40, "blaze_rod", "Hunt Nether foes or demons, trade with demons, bind an imp or cast a contract through your own imp", 3, "Hellsmith", "Cinder Pact"),
    (6, "dreamer", "Dream Walker", 50, "phantom_membrane", "Return safely from later visits to the Dream", 1, "Mist Walker", "Oracle"),
)
STEPS = (
    ("branch", "Branch", 3),
    ("vow", "Vow", 6),
    ("art", "Technique", 10),
    ("mastery", "Mastery", 15),
)


def resources():
    chapter = ['{', '\tdefault_hide_dependency_lines: false', '\tdefault_quest_shape: ""',
               '\tfilename: "witchery_paths"', '\tgroup: "5F2CCE8075FCC994"',
               '\ticon: "witchery:book_seven_paths"', '\tid: "65AA002000000001"',
               '\torder_index: 41', '\tquest_links: [ ]', '\tquests: [']
    result = {}
    for row, (number, key, path, level, icon, deed, base, first, second) in enumerate(PATHS):
        prerequisite = {
            "vampire": "Become a vampire first. ",
            "wolf": "Become a werewolf first. ",
            "dreamer": "Wake from the Dream once to unlock this study. ",
        }.get(key, "")
        steps = (
            f"{prerequisite}At RPG level {level}, study {path} in your Field Grimoire. {deed}. Open Talents and choose {first} or {second}.",
            "Swear Solitary Flame for a longer boon with a longer drawback, or Keeper’s Pact for faster recovery near your familiar.",
            f"Your {path} branch offers two techniques. Compare the two choices in Talents. Use the Craft page to compare the linked Witchery perks. Your gift invokes the chosen technique.",
            "Twin Art casts both techniques together and keeps both Witchery perks. Living Art triggers your chosen technique on a matching deed once per 30 seconds. Your regular cast still works.",
        )
        for col, (kind, label, multiple) in enumerate(STEPS):
            index = 4 * number + col + 1
            advancement = f"{key}_{kind}"
            result[ADVANCEMENTS / (advancement + ".json")] = '{ "criteria": { "sealed": { "trigger": "minecraft:impossible" } } }\n'
            chapter.append('\t\t{')
            if col:
                chapter.append(f'\t\t\tdependencies: ["{0x65AA002100000000 + index - 1:016X}"]')
            chapter.extend(['\t\t\tdescription: [', f'\t\t\t\t"{steps[col]}"', '\t\t\t\t""',
                            f'\t\t\t\t"Reach {base * multiple} total training deeds on this study and make the rank {col + 3} choice in Talents."'])
            if col == 0:
                chapter.append('\t\t\t\t"Craft Witchcraft: The Seven Paths with a book, ink sac, feather and amethyst shard. Each row is optional."')
            if col == 3:
                chapter.append('\t\t\t\t"Team quests record past accomplishments. Your Field Grimoire shows your character’s current choices."')
            chapter.extend(['\t\t\t]', f'\t\t\ticon: "minecraft:{icon}"',
                            f'\t\t\tid: "{0x65AA002100000000 + index:016X}"',
                            f'\t\t\tsubtitle: "Rank {col + 3} • {base * multiple} deeds"',
                            '\t\t\ttasks: [{', f'\t\t\t\tadvancement: "witchery:chronicle/paths/{advancement}"',
                            '\t\t\t\tcriterion: ""', f'\t\t\t\tid: "{0x65AA002200000000 + index:016X}"',
                            '\t\t\t\ttype: "advancement"', '\t\t\t}]', f'\t\t\ttitle: "{path} • {label}"',
                            f'\t\t\tx: {col * 2.25:.2f}d', f'\t\t\ty: {row * 1.75:.2f}d', '\t\t}'])
    chapter.extend(['\t]', '\ttitle: "Witchery • The Seven Paths"', '}', ''])
    result[CHAPTER] = '\n'.join(chapter)
    return result


def check(write=False):
    files = resources()
    if len(files) != 29:
        raise ValueError("Expected seven rows of four choices plus the chapter")
    for path, expected in files.items():
        if write:
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_text(expected, encoding="utf-8")
        elif not path.exists() or path.read_text(encoding="utf-8") != expected:
            raise SystemExit(f"Rebuild {path.name} with python3 tools/path_quests.py --write")
    return [file.relative_to(ROOT / "src/main/resources").as_posix() for file in files if file != CHAPTER]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    check(parser.parse_args().write)

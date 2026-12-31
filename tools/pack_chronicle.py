"""Validate standalone resources and package one Forge JAR with its player guides."""

import argparse
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZIP_DEFLATED, ZipFile

if __package__:
    from . import path_quests
else:
    import path_quests

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
KEYS = ("roots", "chalk", "moon", "coven", "fire", "dream", "veil", "elder")
LEVELS = (1, 10, 20, 30, 40, 50, 65, 80)


def require(condition, reason):
    if not condition:
        raise SystemExit(reason)


def validate(jar):
    sources = ["assets/witchery/lang/en_us.json"]
    for file, expected in path_quests.resources().items():
        if file == path_quests.CHAPTER:
            continue
        require(file.read_text(encoding="utf-8") == expected, f"Stale advancement {file.name}")
        sources.append(file.relative_to(RESOURCES).as_posix())
    names = json.loads((RESOURCES / "assets/witchery/lang/en_us.json").read_text(encoding="utf-8"))
    def check_item(name, craft=False):
        require("item.witchery." + name in names, f"Missing item name for {name}")
        sources.append(f"assets/witchery/models/item/{name}.json")
        if craft:
            path = f"data/witchery/recipes/{name}.json"
            recipe = json.loads((RESOURCES / path).read_text(encoding="utf-8"))
            require(recipe["result"]["item"] == "witchery:" + name, f"Wrong output for {name}")
            sources.append(path)
            return sorted(item["item"] for item in recipe["ingredients"])
    require(check_item("field_grimoire", craft=True) ==
            ["minecraft:book", "minecraft:feather", "minecraft:ink_sac", "minecraft:wheat_seeds"],
            "Field Grimoire recipe mismatch")
    require(check_item("book_seven_paths", craft=True) ==
            ["minecraft:amethyst_shard", "minecraft:book", "minecraft:feather", "minecraft:ink_sac"],
            "Guidebook recipe mismatch")
    for name in ("soul_reliquary", "gravewatch", "lucid_thread", "bark_graft", "prism_shard",
                 "blood_chart", "ash_chart", "veil_chart", "glass_heart"):
        check_item(name, name in {"gravewatch", "bark_graft", "blood_chart", "ash_chart", "veil_chart"})
    sources.extend(["assets/witchery/blockstates/gravewatch.json", "assets/witchery/models/block/gravewatch.json",
                    "data/witchery/loot_tables/blocks/gravewatch.json", "data/witchery/recipes/rite_of_the_soul_reliquary.json"])
    rite = json.loads((RESOURCES / sources[-1]).read_text())
    require(rite["night_only"] and rite["power"] == 2000 and rite["result"]["item"] == "witchery:soul_reliquary",
            "Reliquary ritual mismatch")
    for pet in ("raven", "snake", "wolf", "imp"):
        check_item(pet + "_charm", craft=True)
        require("entity.witchery.coven_" + pet in names, f"Missing companion name for {pet}")
    for faction, focus in (("blood", "blood_scepter"), ("ash", "ash_brand"), ("veil", "hollow_bough")):
        check_item(faction + "_sigil")
        check_item(focus)
        for piece in ("helmet", "chestplate", "leggings", "boots"):
            ingredients = check_item(faction + "_" + piece, craft=True)
            require(ingredients == ["minecraft:gold_ingot", f"minecraft:leather_{piece}", f"witchery:{faction}_sigil"],
                    f"Wrong ingredients for {faction} {piece}")
    for key in KEYS:
        source = f"data/witchery/advancements/chronicle/{key}.json"
        rule = json.loads((RESOURCES / source).read_text(encoding="utf-8"))
        require(rule["criteria"]["sealed"]["trigger"] == "minecraft:impossible", f"Wrong trigger for {key}")
        sources.append(source)
    for zone in ("dream", "mirror", "torment"):
        sources.append(f"data/witchery/dimension/{zone}.json")
    for source in sources:
        json.loads((RESOURCES / source).read_text(encoding="utf-8"))
    if jar:
        with ZipFile(jar) as archive:
            for source in sources:
                require(json.loads(archive.read(source)) == json.loads((RESOURCES / source).read_text(encoding="utf-8")),
                        f"Stale resource in JAR: {source}")
            for entry in ("chronicle/FieldGrimoire", "chronicle/Specializations", "chronicle/PathGuide",
                          "chronicle/TalentPages", "chronicle/PathArt", "chronicle/PathPerks", "chronicle/GraveHost", "chronicle/NightAdversary",
                          "chronicle/SoulReliquary", "chronicle/Gravewatch", "chronicle/GravewatchBlock",
                          "chronicle/DreamBounties", "chronicle/MirrorChart", "chronicle/GlassHeart", "item/BarkBeltItem$Graft",
                          "chronicle/RelicFocus", "chronicle/Regalia", "integration/ExileCombat", "entity/CovenCompanion",
                          "client/renderer/CompanionRenderer", "client/renderer/NightAdversaryRenderer"):
                require(f"art/arcane/witchery/{entry}.class" in archive.namelist(), f"Missing {entry}")
            require(not any(key.startswith("config/ftbquests/") for key in archive.namelist()), "Overlay bundled into mod")



def test_bundle(jar):
    version = re.search(r"^mod_version=(.+)$", (ROOT / "gradle.properties").read_text(), re.MULTILINE)[1].strip()
    with ZipFile(jar) as archive:
        metadata = archive.read("META-INF/mods.toml").decode("utf-8")
        require(f'version="{version}"' in metadata, "Wrong Witchery version for this branch")
        require(archive.testzip() is None, "Unreadable JAR")
    name = f"witchery-{version}.jar"
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    readme = f"""Witchery Standalone {version}
Minecraft 1.20.1 · Forge 47.4.10 · Java 17 · Protocol 108S

Start with a disposable world or a full backup.
Install the one Witchery JAR from mods on client and server. Remove older copies first.
Do not combine editions. No pack configuration, Mine and Slash or FTB Quests is needed.
The local profile is separate from any RPG slots. Sealed creatures stay with the original slot.

Craft the Field Grimoire with a book, ink sac, feather and wheat seeds.
Open Journey for the campaign. Choose studies in Paths and specializations in Talents.
Replace the seeds with an amethyst shard for Witchcraft: The Seven Paths.

Read Witchery-Expeditions.md for the new content and Witchery-Chronicle-Guide.md for progression.
The talent diagrams in the PDF are shared. Ignore its Craft to Exile level and quest instructions.

SHA-256
{digest}  mods/{name}
"""
    target = ROOT / "build/distributions" / f"witchery-{version}-test.zip"
    target.parent.mkdir(parents=True, exist_ok=True)
    trees = ROOT / "docs/Witchery-Seven-Paths-Guide.pdf"
    require(trees.read_bytes().startswith(b"%PDF-"), "Missing illustrated guide")
    with ZipFile(target, "w", compression=ZIP_DEFLATED) as bundle:
        bundle.write(trees, trees.name)
        bundle.write(ROOT / "docs/EXPEDITIONS.md", "Witchery-Expeditions.md")
        bundle.writestr("Witchery-Chronicle-Setup.txt", readme)
        guide = (ROOT / "docs/CHRONICLE.md").read_text(encoding="utf-8")
        guide = guide.replace("](EXPEDITIONS.md)", "](Witchery-Expeditions.md)")
        guide = guide.replace("](../", "](https://github.com/Russianranger/witchery/blob/feature/standalone-witchery/")
        bundle.writestr("Witchery-Chronicle-Guide.md", guide)
        bundle.write(jar, "mods/" + name)
    with ZipFile(target) as bundle:
        require(bundle.testzip() is None and hashlib.sha256(bundle.read("mods/" + name)).hexdigest() == digest,
                "Invalid test bundle")
    print(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, help="Also check the built mod's resources")
    parser.add_argument("--check", action="store_true", help="Skip ZIP creation")
    parser.add_argument("--bundle", action="store_true", help="Package the standalone JAR and guides")
    args = parser.parse_args()
    if args.bundle and (not args.jar or args.check):
        parser.error("--bundle requires --jar and cannot be combined with --check")
    validate(args.jar)
    print("Checked standalone items, recipes, dimensions, books and advancements.")
    if args.bundle:
        test_bundle(args.jar)


if __name__ == "__main__":
    main()

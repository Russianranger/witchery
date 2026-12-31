"""Check the CTE overlay and optionally package the local mod for a private test instance."""

import argparse
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZIP_DEFLATED, ZipFile

if __package__:
    from . import path_quests, ledger_quests, station_models, check_content
else:
    import path_quests, ledger_quests, station_models, check_content

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "pack/cte2-2.1.4"
CONFIG = PACK / "config"
DATA = CONFIG / "openloader/data/witchery_chronicle"
QUEST = CONFIG / "ftbquests/quests/chapters/witchery_chronicle.snbt"
RESOURCES = ROOT / "src/main/resources"
KEYS = ("roots", "chalk", "moon", "coven", "fire", "dream", "veil", "elder")
LEVELS = (1, 10, 20, 30, 40, 50, 65, 80)


def require(condition, reason):
    if not condition:
        raise SystemExit(reason)


def validate(jar):
    text = QUEST.read_text(encoding="utf-8")
    ids = re.findall(r'\bid: "([0-7][A-F0-9]{15})"', text)
    require(len(ids) == len(set(ids)) == 17, "Expected a unique chapter, eight quests and eight tasks")
    require(re.findall(r'dependencies: \["(\w+)"\]', text) == ids[1:-2:2], "Broken quest chain")
    require(tuple(re.findall(r'advancement: "witchery:chronicle/(\w+)"', text)) == KEYS, "Unexpected chapter order")
    require(tuple(map(int, re.findall(r'subtitle: "RPG level (\d+)"', text))) == LEVELS, "Wrong RPG gates")
    require(text.count('type: "advancement"') == len(KEYS), "Expected one advancement per quest")
    require(json.loads((DATA / "pack.mcmeta").read_text(encoding="utf-8"))["pack"]["pack_format"] == 15,
            "Expected a Minecraft 1.20.1 data pack")
    payload = [QUEST, path_quests.CHAPTER, DATA / "pack.mcmeta"]
    payload.extend(p for p in ledger_quests.resources() if p.suffix == ".snbt")
    extra_ids = re.findall(r'\bid: "([0-7][A-F0-9]{15})"', path_quests.CHAPTER.read_text(encoding="utf-8"))
    require(len(extra_ids) == 57 and len(set(ids + extra_ids)) == 74, "Duplicate or missing FTB quest IDs")
    sources = ["assets/witchery/lang/en_us.json"]
    sources.extend(ledger_quests.validate())
    sources.extend(station_models.validate())
    for name in ("covenant_hearth", "grand_altar", "spirit_well", "greenhouse", "soul_forge", "binding_chamber",
                 "observatory", "enchanted_granary", "arcane_library", "witching_post", "broom_landing_pad", "mirror_nexus"):
        sources.extend([f"assets/witchery/blockstates/{name}.json", f"assets/witchery/models/block/{name}.json",
                        f"assets/witchery/models/item/{name}.json", f"data/witchery/recipes/{name}.json",
                        f"data/witchery/loot_tables/blocks/{name}.json"])
    sources.extend(path_quests.check())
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
    stations = ("broom_bench", "wand_table")
    products = ("goblin_rivet", "amber_resin", "moon_glass", "thorn_silk")
    orders = ("smith_bundle", "forester_bundle", "glass_bundle", "weaver_bundle")
    for name in stations:
        sources.extend([f"assets/witchery/blockstates/{name}.json", f"assets/witchery/models/block/{name}.json",
                        f"data/witchery/loot_tables/blocks/{name}.json"])
    for name in products:
        check_item(name)
    for name in (*stations, *orders, "twine_binding", "prism_setting"):
        check_item(name, True)
    for socket in ("shaft", "brush", "charm", "grip", "core", "tip"):
        suffix = "_" + socket
        fittings = [key.split(".")[-1] for key in names if key.startswith("workshop.witchery.") and key.endswith(suffix)]
        require(len(fittings) == {"core": 11, "tip": 18}.get(socket, 4), f"Unexpected choices for {socket}")
        materials = set()
        for name in fittings:
            ingredients = check_item(name, True)
            materials.update(part for part in products if "witchery:" + part in ingredients)
        require(materials == set(products), f"Each trade should supply one {socket}")
    sources.extend(f"assets/witchery/models/item/workshop_{shape}.json"
                   for shape in ("shaft", "brush", "charm", "grip", "core", "tip", "bundle"))
    sources.extend(f"data/witchery/advancements/recipes/workshop/{name}.json" for name in ("supplies", "parts", "homestead"))
    sources.extend(f"data/witchery/recipes/{name}.json"
                   for name in ("rivet_chain", "resin_torches", "moon_lantern", "silk_leads"))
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
    for zone, low, high in (("dream", 50, 65), ("mirror", 65, 80), ("torment", 80, 100)):
        path = DATA / f"data/mmorpg/mmorpg_dimension/witchery_{zone}.json"
        rule = json.loads(path.read_text(encoding="utf-8"))
        require(rule["dimension_id"] == "witchery:" + zone, f"Wrong dimension for {zone}")
        require((rule["min_lvl"], rule["max_lvl"]) == (low, high), f"Wrong range for {zone}")
        require(rule["exp_multi"] == rule["all_drop_multi"] == 1.0, "Unexpected reward multiplier")
        payload.append(path)
        sources.append(f"data/witchery/dimension/{zone}.json")
    weapon = DATA / "data/witchery/weapon_attributes/arthana.json"
    require(json.loads(weapon.read_text(encoding="utf-8"))["parent"] == "bettercombat:dagger", "Wrong Arthana moveset")
    payload.append(weapon)
    for source in sources:
        json.loads((RESOURCES / source).read_text(encoding="utf-8"))
    if jar:
        check_content.jar(jar)
        with ZipFile(jar) as archive:
            for source in sources:
                require(json.loads(archive.read(source)) == json.loads((RESOURCES / source).read_text(encoding="utf-8")),
                        f"Stale resource in JAR: {source}")
            for entry in ("chronicle/Divination", "chronicle/OracleBrew", "chronicle/UrnArts", "block/StationBlock",
                          "chronicle/Ledger", "client/LedgerScreen", "chronicle/FieldNotes", "chronicle/RitualStudy",
                          "chronicle/Homestead", "chronicle/Adventures", "chronicle/Retinue", "chronicle/Skycraft",
                          "chronicle/FieldGrimoire", "chronicle/Specializations", "chronicle/PathGuide",
                          "chronicle/TalentPages", "chronicle/PathArt", "chronicle/PathPerks", "chronicle/GraveHost", "chronicle/NightAdversary",
                          "chronicle/SoulReliquary", "chronicle/Gravewatch", "chronicle/GravewatchBlock",
                          "chronicle/DreamBounties", "chronicle/MirrorChart", "chronicle/GlassHeart", "item/BarkBeltItem$Graft",
                          "workshop/Fitting", "workshop/Commission", "workshop/WorkshopMenu", "workshop/WorkshopBlock",
                          "client/screen/WorkshopScreen", "workshop/WorkshopItem",
                          "chronicle/RelicFocus", "chronicle/Regalia", "integration/ExileCombat", "entity/CovenCompanion",
                          "client/renderer/CompanionRenderer", "client/renderer/NightAdversaryRenderer"):
                require(f"art/arcane/witchery/{entry}.class" in archive.namelist(), f"Missing {entry}")
            require(not any(key.startswith("config/ftbquests/") for key in archive.namelist()), "Overlay bundled into mod")
    return payload


def test_bundle(jar, payload):
    version = re.search(r"^mod_version=(.+)$", (ROOT / "gradle.properties").read_text(), re.MULTILINE)[1].strip()
    with ZipFile(jar) as archive:
        metadata = archive.read("META-INF/mods.toml").decode("utf-8")
        require(f'version="{version}"' in metadata, "Wrong Witchery version for this branch")
        require(archive.testzip() is None, "Unreadable JAR")
    name = f"witchery-{version}.jar"
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    readme = f"""Witchery Chronicle {version} for Craft to Exile 2 v2.1.4
Minecraft 1.20.1 · Forge 47.4.23 · Java 17

Chronicle 12 uses protocol 114. Match this edition and version on both sides.
This private test build includes the mod and 29 optional pack configuration files.
Start with a copy of the pack and a fresh world. Back up existing worlds before testing.

1. Close the client and server. Move any previous Witchery JAR out of mods.
2. Merge mods and config from this archive into the copied instance. Keep other files.
   If you already customized the Chronicle quest or data pack, compare those files first.
3. Use the same build on the client and server. Select a Mine and Slash character.
4. Craft a book, ink sac, feather and wheat seeds together. Open the Field Grimoire.
   Check your slot and level, harvest three mature witch crops and seal Journey page 1.
   Nights page 1 enables challenges. Page 2 separately invites hostile patrols after two seals.
5. Press U (default) and choose Development. Look for Witchery • The Sleeping Bell and
   Witchery • The Seven Paths, plus 22 chapters tracking 273 field notes.
6. Craft a second book, ink sac, feather and amethyst shard together to read Witchcraft:
   The Seven Paths. This is a reference book. Choose in Talents. Select Craft there to review your perks.
7. To undo this test, return to your original instance and world.

Use the separate standalone edition for local profiles and Forge combat without the pack.
The full modpack client and existing-world migration still need testing.

Open Field Grimoire → Ledger → Greater paths to take an oath or use /witcherypaths.
Open Field Grimoire → Ledger to begin. Read LEDGER.md for stations, expeditions and costs.
Start with CHRONICLE-12.md for save notes and rewards. Pages 75–86 of The Seven Paths cover trials and parts.
See pages 43–44 of the illustrated Chronicle 12 PDF for mastery and save changes. GREATER-PATHS.md covers wand controls.
Read GLASS.md for Baba Yaga, Leonard, the crystal ball and six new brew effects.
Read SKYCRAFT.md for flying, glyphs, companions, rites and chapter rewards.
Read Witchery-Workshop.md for both worktables, the original 24 fittings and Hobgoblin orders.
Read Witchery-Expeditions.md for mirror trials, spirits, bark and undead transport.
Open Witchery-Seven-Paths-Guide.pdf for the existing talent trees and ritual instructions.
Read Witchery-Chronicle-Guide.md offline or see the latest player guide
https://github.com/Russianranger/witchery/blob/feature/supernatural-progression/docs/CHRONICLE.md

SHA-256
{digest}  mods/{name}
"""
    target = ROOT / "build/distributions" / f"witchery-{version}-cte2-2.1.4-test.zip"
    trees = ROOT / "docs/Witchery-Seven-Paths-Guide.pdf"
    require(trees.read_bytes().startswith(b"%PDF-"), "Missing illustrated guide")
    with ZipFile(target, "w", compression=ZIP_DEFLATED) as bundle:
        bundle.write(trees, trees.name)
        bundle.write(ROOT / "docs/Witchery-Chronicle-12-Field-Guide.pdf", "Witchery-Chronicle-12-Field-Guide.pdf")
        bundle.write(ROOT / "docs/CHRONICLE-12.md", "CHRONICLE-12.md")
        bundle.write(ROOT / "docs/GREATER-PATHS.md", "GREATER-PATHS.md")
        bundle.write(ROOT / "docs/CROSSROADS.md", "CROSSROADS.md")
        bundle.write(ROOT / "docs/LEDGER.md", "LEDGER.md")
        bundle.write(ROOT / "docs/GLASS.md", "GLASS.md")
        bundle.write(ROOT / "docs/SKYCRAFT.md", "SKYCRAFT.md")
        bundle.write(ROOT / "docs/WORKSHOP.md", "Witchery-Workshop.md")
        for screenshot in ("workshop-broom.png", "workshop-wand.png"):
            bundle.write(ROOT / "docs" / screenshot, screenshot)
        bundle.write(ROOT / "docs/EXPEDITIONS.md", "Witchery-Expeditions.md")
        bundle.writestr("Witchery-Chronicle-Setup.txt", readme)
        guide = (ROOT / "docs/CHRONICLE.md").read_text(encoding="utf-8")
        guide = guide.replace("](WORKSHOP.md)", "](Witchery-Workshop.md)")
        guide = guide.replace("](EXPEDITIONS.md)", "](Witchery-Expeditions.md)")
        guide = guide.replace("](../", "](https://github.com/Russianranger/witchery/blob/feature/supernatural-progression/")
        bundle.writestr("Witchery-Chronicle-Guide.md", guide)
        bundle.write(jar, "mods/" + name)
        for path in payload:
            bundle.write(path, path.relative_to(PACK).as_posix())
    with ZipFile(target) as bundle:
        require(bundle.testzip() is None and hashlib.sha256(bundle.read("mods/" + name)).hexdigest() == digest,
                "Invalid test bundle")
    print(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, help="Also check the built mod's resources")
    parser.add_argument("--check", action="store_true", help="Skip ZIP creation")
    parser.add_argument("--bundle", action="store_true", help="Package the supplied JAR and configuration for testing")
    args = parser.parse_args()
    if args.bundle and (not args.jar or args.check):
        parser.error("--bundle requires --jar and cannot be combined with --check")
    payload = validate(args.jar)
    print("Checked 9 expedition items, 4 charms, 3 equipment sets, 3 foci, 2 books, 309 advancement links, 3 dimension ranges and the Arthana moveset.")
    if not args.check:
        target = ROOT / "build/distributions/witchery-chronicle-cte2-2.1.4.zip"
        target.parent.mkdir(exist_ok=True, parents=True)
        with ZipFile(target, "w", compression=ZIP_DEFLATED) as archive:
            for path in payload:
                archive.write(path, path.relative_to(PACK).as_posix())
        print(target)
        if args.bundle:
            test_bundle(args.jar, payload)


if __name__ == "__main__":
    main()

"""Check the optional CTE overlay and build an archive containing only its configuration."""

import argparse
import json
from pathlib import Path
import re
from zipfile import ZIP_DEFLATED, ZipFile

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
    payload = [QUEST, DATA / "pack.mcmeta"]
    sources = ["data/witchery/recipes/field_grimoire.json", "assets/witchery/models/item/field_grimoire.json"]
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
        with ZipFile(jar) as archive:
            for source in sources:
                require(json.loads(archive.read(source)) == json.loads((RESOURCES / source).read_text(encoding="utf-8")),
                        f"Stale resource in JAR: {source}")
            require("art/arcane/witchery/chronicle/FieldGrimoire.class" in archive.namelist(), "Missing grimoire")
            require(not any(key.startswith("config/ftbquests/") for key in archive.namelist()), "Overlay bundled into mod")
    return payload


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, help="Also check the built mod's resources")
    parser.add_argument("--check", action="store_true", help="Skip ZIP creation")
    args = parser.parse_args()
    payload = validate(args.jar)
    print("Checked 8 advancement links, 3 dimension ranges and the Arthana moveset.")
    if not args.check:
        target = ROOT / "build/distributions/witchery-chronicle-cte2-2.1.4.zip"
        target.parent.mkdir(exist_ok=True, parents=True)
        with ZipFile(target, "w", compression=ZIP_DEFLATED) as archive:
            for path in payload:
                archive.write(path, path.relative_to(PACK).as_posix())
        print(target)


if __name__ == "__main__":
    main()

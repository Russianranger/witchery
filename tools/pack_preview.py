"""Validate the native port and build a fresh-world test ZIP with its recipe index."""
import argparse
import check_content
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parents[1]
GUIDE = "Witchery-Chronicle-12-Field-Guide.pdf"


def package(jar):
    check_content.jar(jar)
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    with ZipFile(jar) as src:
        names = set(src.namelist())
        if src.testzip() is not None or "art/arcane/witchery/chronicle/NativeWitchery.class" not in names:
            raise ValueError("Choose the built native 1.21.1 jar")
        if "art/arcane/witchery/Witchery.class" in names or any(n.startswith("data/witchery/recipes/") for n in names):
            raise ValueError("The preview contains legacy runtime files")
        recipes = sorted(n for n in names if n.startswith("data/witchery/recipe/") and n.endswith(".json"))
        if len(recipes) < 60:
            raise ValueError("Missing native recipes")
        lang = json.loads(src.read("assets/witchery/lang/en_us.json"))
        lines = []
        for name in recipes:
            recipe = json.loads(src.read(name))
            key = Path(name).stem
            if recipe["result"]["id"] != "witchery:" + key or "assets/witchery/models/item/" + key + ".json" not in names:
                raise ValueError(name)
            title = lang.get("block.witchery." + key) or lang["item.witchery." + key]
            if "block.witchery." + key in lang:
                src.getinfo("data/witchery/loot_table/blocks/" + key + ".json")
                src.getinfo("assets/witchery/blockstates/" + key + ".json")
            items = [i["item"].split(":")[1].replace("_", " ") for i in recipe["ingredients"]]
            lines.append("| " + title + " | " + ", ".join(items) + " |")
    index = "# Standalone 1.21.1 recipes\n\nUse a crafting grid. Order does not matter. Repeated ingredients use separate slots.\n\n| Makes | Ingredients |\n| --- | --- |\n"
    out = ROOT / "build/distributions" / (jar.stem + "-mc1.21.1-test.zip")
    out.parent.mkdir(exist_ok=True, parents=True)
    with ZipFile(out, "w", compression=ZIP_DEFLATED) as archive:
        archive.write(jar, "mods/" + jar.name)
        archive.write(ROOT / "docs" / GUIDE, GUIDE)
        archive.write(ROOT / "docs" / "GREATER-PATHS.md", "GREATER-PATHS.md")
        archive.write(ROOT / "docs/CHRONICLE-12.md", "CHRONICLE-12.md")
        handoff = (ROOT / "HANDOFF.md").read_text(encoding="utf-8")
        for name in (GUIDE, "CHRONICLE-12.md", "GREATER-PATHS.md"):
            handoff = handoff.replace("](docs/" + name + ")", "](" + name + ")")
        handoff = handoff.replace("](docs/", "](https://github.com/Russianranger/witchery/blob/feature/standalone-1.21.1/docs/")
        archive.writestr("HANDOFF.md", handoff)
        readme = (ROOT / "README.md").read_text()
        readme = readme.replace("the recipe files in [the native data folder](src/forge121/resources/data/witchery/recipe)", "[the included recipe index](Recipes.md)")
        readme = readme.replace("](docs/" + GUIDE, "](" + GUIDE).replace("](docs/GREATER-PATHS.md)", "](GREATER-PATHS.md)")
        readme = readme.replace("](docs/CHRONICLE-12.md)", "](CHRONICLE-12.md)")
        archive.writestr("README.md", readme)
        archive.writestr("Recipes.md", index + "\n".join(sorted(lines)) + "\n")
        archive.writestr("SHA256SUMS.txt", digest + "  mods/" + jar.name + "\n")
    with ZipFile(out) as archive:
        if archive.testzip() or hashlib.sha256(archive.read("mods/" + jar.name)).hexdigest() != digest:
            raise ValueError("Invalid preview archive")
    return out


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", required=True, type=Path)
    print(package(parser.parse_args().jar))

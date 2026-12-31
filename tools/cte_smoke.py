"""Run the Chronicle tests against selected mods from a local CTE 2.1.4 instance. Python 3.11+."""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
MODS = set("""ancient_obelisks architectury curios dungeon_realm ftblibrary ftbquests ftbteams
              sophisticatedbackpacks sophisticatedcore library_of_exile mca mmorpg mns_compat openloader playeranimator the_harvest""".split())
PACKAGE = Path("art/arcane/witchery")


def selected_mods(instance):
    mods = {}
    for jar in (instance / "mods").glob("*.jar"):
        with ZipFile(jar) as archive:
            try:
                text = archive.read("META-INF/mods.toml").decode("utf-8-sig")
            except KeyError:
                continue
            if not any(mod in text for mod in MODS):
                continue
            for entry in tomllib.loads(text).get("mods", []):
                mod = entry["modId"]
                if mod in MODS:
                    if mod in mods:
                        raise SystemExit(f"Duplicate mod {mod} in {instance / 'mods'}")
                    mods[mod] = jar
    if MODS - mods.keys():
        raise SystemExit("Required mods missing: " + ", ".join(sorted(MODS - mods.keys())))
    return mods


def copy(source, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    if source.is_dir():
        shutil.copytree(source, target, dirs_exist_ok=True)
    else:
        shutil.copyfile(source, target)


def prepare(project, instance, mods):
    for name in ("settings.gradle", "gradle.properties", "build.gradle", "src/main", "src/generated",
                 "src/gameTest/resources"):
        copy(ROOT / name, project / name)
    tests = Path("src/gameTest/java") / PACKAGE
    for part in ("chronicle", "GameTestConfigIsolation.java"):
        copy(ROOT / tests / part, project / tests / part)
    copy(ROOT / "tools/packtest", project / tests / "chronicle")
    for mod, jar in mods.items():
        with jar.open("rb") as source:
            version = hashlib.file_digest(source, "sha256").hexdigest()[:16]
        copy(jar, project / "extra-mods-1.20.1" / f"{mod}-{version}.jar")
    for name in ("config/openloader/data/cte_configuration/data/curios/tags/items/back.json",
                 "config/openloader/data/cte_configuration/pack.mcmeta",
                 "config/ftbquests/quests/chapter_groups.snbt", "config/ftbquests/quests/data.snbt",
                 "defaultconfigs/mine_and_slash_compatibility-server.toml"):
        copy(instance / name, project / "fixture" / name)
    common = Path("config/sophisticatedcore-common.toml")
    if (instance / common).is_file():
        copy(instance / common, project / "fixture" / common)
    copy(ROOT / "pack/cte2-2.1.4/config", project / "fixture/config")
    # MCA uses SRG names directly in mixin annotations. A default refmap lets ForgeGradle
    # translate them with its SRG-to-official mapping in the development server only.
    (project / "src/main/resources/mixin.refmap.json").write_text('{"mappings":{},"data":{}}', encoding="utf-8")
    # Only this disposable project's test compiler sees the optional mod APIs.
    with (project / "build.gradle").open("a", encoding="utf-8") as gradle:
        gradle.write("""
sourceSets.gameTest.compileClasspath += configurations.runtimeClasspath
minecraft.runs.gameTestServer.workingDirectory project.file('fixture')
""")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("instance", type=Path, help="Folder containing mods, config and defaultconfigs")
    parser.add_argument("--gradle", help="Gradle 8.8 executable, defaults to the project wrapper")
    parser.add_argument("--offline", action="store_true", help="Require cached Forge and build dependencies")
    args = parser.parse_args()
    command = [args.gradle] if args.gradle else (
        [str(ROOT / "gradlew.bat")] if os.name == "nt" else ["sh", str(ROOT / "gradlew")])
    if args.offline:
        command.append("--offline")
    mods = selected_mods(args.instance)
    (ROOT / "build").mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=ROOT / "build", prefix="cte-smoke-") as tmp:
        project = Path(tmp)
        prepare(project, args.instance, mods)
        subprocess.run(command + ["-Pforge_version=47.4.23", "-PwithAuramMods", "runGameTestServer",
                                  "-x", "downloadAssets"], cwd=project, check=True)


if __name__ == "__main__":
    main()

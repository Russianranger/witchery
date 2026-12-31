"""Audit Witchery resources from a checkout or an actual packaged Forge JAR.

Exact recipe keys compare ingredients, tags and NBT as written. Runtime tag
overlap from another mod and conditional alternatives still need pack tests.
"""
import argparse
import json
import re
from collections import Counter
from pathlib import Path
from zipfile import ZipFile


def unique(pairs):
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError(f"Duplicate JSON member {next(k for k,n in Counter(k for k,_ in pairs).items() if n>1)}")
    return result


def freeze(x):
    return json.dumps(x, sort_keys=True, separators=(",", ":"))


def signatures(r):
    """Yield the keys of recipes that share a matcher, including mirrored grids."""
    kind = r["type"]
    if kind == "forge:conditional":
        for alternative in r["recipes"]:
            yield from signatures(alternative["recipe"])
    elif "pattern" in r and "key" in r:
        rows = [s for s in r["pattern"]]
        if not rows or len({len(s) for s in rows}) != 1:
            raise ValueError("Uneven crafting pattern")
        symbols = set("".join(rows)) - {" "}
        if not symbols or set(r["key"]) != symbols:
            raise ValueError("Missing or unused crafting key")
        while not rows[0].strip():
            rows.pop(0)
        while not rows[-1].strip():
            rows.pop()
        left = min(len(s)-len(s.lstrip()) for s in rows if s.strip())
        right = max(len(s.rstrip()) for s in rows)
        grid = tuple(tuple(freeze(r["key"].get(ch)) for ch in row[left:right]) for row in rows)
        yield "grid", min(grid, tuple(row[::-1] for row in grid))
        # A shapeless recipe ignores vacant slots inside the bounding rectangle.
        yield "grid-items", tuple(sorted(c for row in grid for c in row if c != "null"))
    elif kind == "minecraft:crafting_shapeless":
        yield "shapeless", tuple(sorted(map(freeze, r["ingredients"])))
    elif kind == "witchery:item_rite":
        yield kind, tuple(sorted(map(freeze, r["sacrifices"]))), freeze(r.get("circles"))
    elif kind in {"witchery:kettle", "witchery:distilling", "witchery:cauldron_ritual"}:
        yield kind, tuple(sorted(map(freeze, r["ingredients"]))), freeze(r.get("trigger"))


def audit(files, read, label):
    assets = "assets/witchery/"
    errors, seen, recipes, models = [], {}, 0, 0
    for name in sorted(files):
        if not name.endswith(".json"):
            continue
        if not name.startswith((assets, "data/", "mod_integration/")):
            continue
        try:
            raw = read(name).decode("utf-8")
            obj = json.loads(raw, object_pairs_hook=unique)
            if name.startswith((assets+"models/", assets+"blockstates/")):
                models += 1
                deps = [assets+"models/"+m+".json" for m in
                        re.findall(r'"(?:model|parent)"\s*:\s*"witchery:([^"]+)"', raw)]
                deps += [assets+"textures/"+s[9:]+".png" for s in obj.get("textures", {}).values()
                         if isinstance(s,str) and s.startswith("witchery:")]
                errors.extend(f"{name} needs {dep}" for dep in deps if dep not in files)
            if not re.match(r"data/witchery/recipes?/", name):
                continue
            recipes += 1
            for key in signatures(obj):
                if key[0] in {"shapeless", "grid-items"}:
                    other = "shapeless" if key[0] == "grid-items" else "grid-items"
                    conflict = seen.get((other,key[1]))
                    if conflict and conflict != name:
                        errors.append(f"Shapeless overlap between {conflict} and {name}")
                    if key[0] == "grid-items":
                        seen[key] = name
                        continue
                previous = seen.setdefault(key, name)
                if previous != name:
                    errors.append(f"Matching {key[0]} inputs in {previous} and {name}")
            for item in re.findall(r'"item"\s*:\s*"witchery:([^"]+)"', raw):
                if assets+"models/item/"+item+".json" not in files:
                    errors.append(f"{name} references missing item model {item}")
        except (ValueError, KeyError, IndexError, TypeError) as err:
            errors.append(f"{name} • {err}")
    if not recipes or not models:
        errors.append("Missing Witchery recipes or models")
    if errors:
        raise ValueError("\n".join(errors))
    print(f"{label} • {recipes} recipes, {models} models and blockstates, no exact conflicts")


def checkout(root):
    files = {}
    for folder in ("main", "generated"):
        resources = root / "src" / folder / "resources"
        for path in resources.rglob("*"):
            if path.is_file():
                name = path.relative_to(resources).as_posix()
                if name in files:
                    raise ValueError(f"Sources overlap at {name}")
                files[name] = path
    audit(files, lambda n: files[n].read_bytes(), root.resolve().name)


def jar(path):
    with ZipFile(path) as src:
        files = set(src.namelist())
        if len(files) != len(src.namelist()) or src.testzip():
            raise ValueError(f"Corrupt or repeated ZIP entry in {path}")
        audit(files, src.read, path.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", nargs="*", type=Path)
    args = parser.parse_args()
    if not args.jars:
        checkout(Path(__file__).resolve().parents[1])
    for artifact in args.jars:
        jar(artifact)

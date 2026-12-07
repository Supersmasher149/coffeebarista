#!/usr/bin/env python3
"""Compare the mod's JSON before data generation with what is in the tree now, semantically.

Every .json file under assets/ and data/ of src/main/resources at the OLD commit (the last one with all of it
hand-written) has to be found in the tree now (src/main/resources and src/generated/resources together) with the same
parsed content. Key order, indentation and number formatting do not matter; list order does, except for the tag value
lists (a tag is a set). Files that exist now but not then are listed as added.

Intentional differences are in INTENTIONAL below, each with its reason, and each is checked to still differ, so an entry
that is no longer needed fails the run like any other difference.

    python3 tools/datagen/compare.py [--old-ref <commit>] [--quiet]

Exit status 0 when nothing differs beyond INTENTIONAL, 1 otherwise. Standard library only.
"""
import argparse
import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# The last commit on which every piece of JSON was hand-written
OLD_REF = "5a779b2"

# path (relative to src/main/resources) -> reason it is allowed to differ. Empty if the generated output is identical.
INTENTIONAL = {
    # 1.21.1: the placed_block trigger's location is a loot condition list, and the generator writes vanilla's own
    # block_state_property one; the hand-written file had the 26.3 match_block object (which 1.21.1 does not read).
    "data/coffeebarista/advancement/planting.json": "location written as vanilla 1.21.1's block_state_property condition",
}

NEW_DIRS = [ROOT / "src/main/resources", ROOT / "src/generated/resources"]
SUBDIRS = ("assets/", "data/")


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], check=True, capture_output=True, text=True).stdout


def resolve_old_ref(ref):
    """The commit to read the hand-written JSON from. On the 1.21.1 port the named master commit is not in this branch's
    history; the port commit that carried it names it in a Ported-From trailer, and that commit's JSON is in the port's
    formats."""
    if subprocess.run(["git", "-C", str(ROOT), "merge-base", "--is-ancestor", ref, "HEAD"], capture_output=True).returncode == 0:
        return ref
    full = git("rev-parse", ref).strip()
    carried = git("log", "--format=%H", "-1", f"--grep=Ported-From: {full}").strip()
    return carried or ref


def old_files(ref):
    out = git("ls-tree", "-r", "--name-only", ref, "--", "src/main/resources")
    prefix = "src/main/resources/"
    for line in out.splitlines():
        rel = line[len(prefix):]
        if rel.endswith(".json") and rel.startswith(SUBDIRS):
            yield rel


def new_files():
    found = {}
    for base in NEW_DIRS:
        if not base.is_dir():
            continue
        for path in base.rglob("*.json"):
            rel = path.relative_to(base).as_posix()
            if rel.startswith(SUBDIRS):
                if rel in found:
                    raise SystemExit(f"{rel} is in both src/main/resources and src/generated/resources")
                found[rel] = path
    return found


def normalise_when(when):
    if set(when) == {"AND"}:
        merged = {}
        for term in when["AND"]:
            term = normalise_when(term)
            if set(term) & set(merged) or "OR" in term or "AND" in term:
                return when  # not a plain conjunction of different properties: leave it be
            merged.update(term)
        return merged
    return {k: "|".join(sorted(v.split("|"))) if isinstance(v, str) else v for k, v in when.items()}


def without_defaults(rel, value):
    """1.21.1's generators write some defaults the hand-written files left out: an icon or recipe result count of 1 and
    a loot pool's bonus_rolls of 0."""
    if not isinstance(value, dict):
        return value
    value = dict(value)
    icon = value.get("display", {}).get("icon") if isinstance(value.get("display"), dict) else None
    if isinstance(icon, dict) and icon.get("count") == 1:
        value["display"] = dict(value["display"], icon={k: v for k, v in icon.items() if k != "count"})
    result = value.get("result")
    if "/recipe/" in rel and isinstance(result, dict) and result.get("count") == 1:
        value["result"] = {k: v for k, v in result.items() if k != "count"}
    if "/loot_table/" in rel and isinstance(value.get("pools"), list):
        value["pools"] = [{k: v for k, v in pool.items() if not (k == "bonus_rolls" and v == 0)} for pool in value["pools"]]
    return value


def normalise(rel, value):
    value = without_defaults(rel, value)
    # A recipe's category is left out of the file when it is "misc", the default
    if "/recipe/" in rel and isinstance(value, dict) and value.get("category") == "misc":
        value = {k: v for k, v in value.items() if k != "category"}
    # A multipart `when` that ANDs conditions on different properties is the same as one condition listing them all, and
    # the alternatives of "a|b" are a set
    if "/blockstates/" in rel and isinstance(value, dict) and isinstance(value.get("multipart"), list):
        value = dict(value, multipart=[dict(part, when=normalise_when(part["when"])) if "when" in part else part
                                       for part in value["multipart"]])
    # A tag is a set: only what it holds matters, not the order it was written in
    if "/tags/" in rel and isinstance(value, dict) and isinstance(value.get("values"), list):
        value = dict(value, values=sorted(value["values"], key=json.dumps))
    return value


def diff(a, b, path="$"):
    """Yield a line for each place two parsed JSON values differ."""
    if type(a) is not type(b) and not (isinstance(a, (int, float)) and isinstance(b, (int, float))):
        yield f"{path}: {json.dumps(a)} != {json.dumps(b)}"
    elif isinstance(a, dict):
        for key in sorted(set(a) | set(b)):
            if key not in a:
                yield f"{path}.{key}: missing before, now {json.dumps(b[key])}"
            elif key not in b:
                yield f"{path}.{key}: {json.dumps(a[key])}, now missing"
            else:
                yield from diff(a[key], b[key], f"{path}.{key}")
    elif isinstance(a, list):
        if len(a) != len(b):
            yield f"{path}: {len(a)} entries != {len(b)} entries ({json.dumps(a)[:120]} vs {json.dumps(b)[:120]})"
        else:
            for i, (x, y) in enumerate(zip(a, b)):
                yield from diff(x, y, f"{path}[{i}]")
    elif a != b:
        yield f"{path}: {json.dumps(a)} != {json.dumps(b)}"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--old-ref", default=OLD_REF, help="commit holding the hand-written JSON (default %(default)s)")
    parser.add_argument("--quiet", action="store_true", help="print only problems and the summary")
    args = parser.parse_args()

    args.old_ref = resolve_old_ref(args.old_ref)
    now = new_files()
    problems = []
    same = 0
    seen = set()
    for rel in sorted(old_files(args.old_ref)):
        seen.add(rel)
        old = json.loads(git("show", f"{args.old_ref}:src/main/resources/{rel}"))
        if rel not in now:
            problems.append(f"MISSING  {rel}: hand-written before, not in the tree now")
            continue
        new = json.loads(now[rel].read_text())
        lines = list(diff(normalise(rel, old), normalise(rel, new)))
        if rel in INTENTIONAL:
            if not lines:
                problems.append(f"STALE    {rel}: listed as an intentional difference but identical now")
            elif not args.quiet:
                print(f"intended {rel}: {INTENTIONAL[rel]}")
            continue
        if lines:
            problems.append(f"DIFFERS  {rel}\n" + "\n".join("    " + line for line in lines))
        else:
            same += 1
    added = sorted(rel for rel in now if rel not in seen)
    for rel in INTENTIONAL:
        if rel not in seen:
            problems.append(f"STALE    {rel}: listed as intentional but was not in {args.old_ref}")

    for problem in problems:
        print(problem)
    if added and not args.quiet:
        print(f"added files not in {args.old_ref}: {len(added)}")
        for rel in added:
            print("  +", rel)
    print(f"{same} files identical, {len(INTENTIONAL)} intentional differences, {len(problems)} problems, "
          f"{len(added)} added ({len(seen)} files before)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""List master's commits that mc/1.21.1 has not carried yet, and say how to carry each.

Standard library only. Run from anywhere inside the repository:

    python3 tools/port/status.py            # plain report
    python3 tools/port/status.py --json     # for other tools

See tools/port/README.md for the workflow.
"""
import argparse
import fnmatch
import json
import re
import subprocess
import sys

CATEGORIES = ("copy", "port", "data", "master-only", "unsorted")
CATEGORY_TEXT = {
    "copy": "copies as is",
    "port": "port by the table",
    "data": "check data formats",
    "master-only": "master-only",
    "unsorted": "not sorted, look by hand",
}
TRAILER = re.compile(r"^\s*Ported-From:\s*([0-9a-fA-F]{7,40})\b", re.M)
CHERRY = re.compile(r"\(cherry picked from commit ([0-9a-fA-F]{7,40})\)")

# First match wins. Patterns are matched against the repository-relative path.
RULES = [
    ("simulation/*", "copy"),
    ("gradle.properties", "master-only"),
    ("build.gradle", "master-only"),
    ("settings.gradle", "master-only"),
    ("gradle/*", "master-only"),
    ("gradlew*", "master-only"),
    (".github/*", "master-only"),
    ("src/main/templates/*", "master-only"),
    ("src/main/java/*", "port"),
    ("src/test/java/*", "port"),
    ("src/gametest/java/*", "port"),
    ("src/datagen/java/*", "port"),  # the providers write the JSON in each version's own format
    ("src/main/resources/data/*.json", "data"),
    ("src/main/resources/assets/*.json", "data"),
    ("src/main/resources/data/*.mcmeta", "data"),
    ("src/main/resources/assets/*.mcmeta", "data"),
    ("src/test/resources/*.json", "data"),
    ("src/gametest/resources/*.json", "data"),
    ("src/main/resources/*", "copy"),  # textures, sounds, the logo
    ("src/test/resources/*", "copy"),
    ("src/gametest/resources/*", "copy"),
    ("src/generated/*", "data"),  # never copied: port the providers in src/datagen and run ./gradlew runData
    ("docs/*", "copy"),
    ("design/*", "copy"),
    ("promo/*", "copy"),
    ("tools/*", "copy"),
    ("*.md", "copy"),
    ("*.txt", "copy"),
    ("COPYING*", "copy"),
    ("LICENSE*", "copy"),
    (".gitignore", "copy"),
    (".gitattributes", "copy"),
]
# Documents that describe master itself and differ on the port branch.
PORT_DIFFERS = ("CLAUDE.md", "README.md", "AGENTS.md")


def git(*args, check=True):
    p = subprocess.run(["git", *args], capture_output=True, text=True, encoding="utf-8")
    if check and p.returncode != 0:
        sys.exit("git %s failed: %s" % (" ".join(args), p.stderr.strip()))
    return p.stdout


def ref_exists(ref):
    return subprocess.run(["git", "rev-parse", "--verify", "--quiet", ref + "^{commit}"],
                          capture_output=True).returncode == 0


def pick_ref(name, label):
    """Prefer the remote copy when it is ahead of (or the same as) the local branch."""
    found = [c for c in (name, "origin/" + name) if ref_exists(c)]
    if not found:
        sys.exit("No %s ref '%s' found. Try: git fetch origin %s" % (label, name, name))
    best = found[0]
    for other in found[1:]:
        # take the one that contains the other
        if subprocess.run(["git", "merge-base", "--is-ancestor", best, other]).returncode == 0:
            best = other
    return best


def classify(path):
    if path in PORT_DIFFERS:
        return "copy"
    for pattern, cat in RULES:
        if fnmatch.fnmatchcase(path, pattern):
            return cat
    return "unsorted"


def patch_id(sha):
    diff = subprocess.run(["git", "show", "--format=", sha], capture_output=True).stdout
    p = subprocess.run(["git", "patch-id", "--stable"], input=diff, capture_output=True)
    out = p.stdout.split()
    return out[0].decode() if out else None


def commit_info(sha):
    subject, body = git("show", "-s", "--format=%s%x00%B", sha).split("\0", 1)
    return subject.strip(), body


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--master", default="master", help="the branch being ported (default master)")
    ap.add_argument("--port", default="mc/1.21.1", help="the port branch (default mc/1.21.1)")
    ap.add_argument("--json", action="store_true", help="machine-readable output")
    ap.add_argument("--all", action="store_true", help="also list master-only commits (hidden otherwise)")
    args = ap.parse_args()

    master = pick_ref(args.master, "master")
    port = pick_ref(args.port, "port")
    base = git("merge-base", master, port).strip()

    # Everything in master that is not an ancestor of the port branch. Commits up to the
    # branch point are ancestors of the port branch, so they count as carried.
    candidates = git("rev-list", "--reverse", "--no-merges", "%s..%s" % (port, master)).split()

    # What the port branch added on top of master.
    port_only = git("rev-list", "--no-merges", "%s..%s" % (master, port)).split()
    trailers, subjects, ids = set(), {}, {}
    for sha in port_only:
        subject, body = commit_info(sha)
        for m in TRAILER.finditer(body):
            trailers.add(m.group(1).lower())
        for m in CHERRY.finditer(body):
            trailers.add(m.group(1).lower())
        subjects.setdefault(subject, sha)
    if candidates and port_only:
        for sha in port_only:
            pid = patch_id(sha)
            if pid:
                ids[pid] = sha

    pending, carried = [], []
    for sha in candidates:
        subject, _ = commit_info(sha)
        how = None
        if any(sha.startswith(t) or t.startswith(sha) for t in trailers):
            how = "trailer"
        else:
            pid = patch_id(sha)
            if pid and pid in ids:
                how = "patch-id"
            elif subject in subjects:
                how = "subject"
        files = [f for f in git("show", "--format=", "--name-only", sha).splitlines() if f]
        cats = {c: [] for c in CATEGORIES}
        for f in files:
            cats[classify(f)].append(f)
        entry = {"sha": sha, "short": sha[:7], "subject": subject, "files": cats}
        if how:
            entry["carried_by"] = how
            carried.append(entry)
            continue
        needs = cats["port"] or cats["data"] or cats["unsorted"]
        if needs:
            entry["action"] = "port"
            entry["command"] = "port by hand, see CLAUDE.md's 26.3 -> 1.21.1 table"
        elif cats["copy"]:
            entry["action"] = "cherry-pick"
            entry["command"] = "git cherry-pick -x %s" % sha[:7]
            if any(f in PORT_DIFFERS for f in cats["copy"]):
                entry["command"] += " (%s differs on the port branch: on a conflict keep both)" % \
                    "/".join(f for f in PORT_DIFFERS if f in cats["copy"])
        else:
            entry["action"] = "skip"
            entry["command"] = "master-only, nothing to carry"
        pending.append(entry)

    shown = [e for e in pending if args.all or e["action"] != "skip"]
    result = {"master": master, "port": port, "branch_point": base,
              "pending": pending, "carried_by_fallback": carried}

    if args.json:
        json.dump(result, sys.stdout, indent=2)
        print()
        return

    print("%s is carrying master up to %s." % (port, base[:7]))
    if carried:
        print("%d later commit(s) matched by trailer, patch-id or subject." % len(carried))
    if not shown:
        print("Nothing pending: %s has everything in %s." % (port, master))
        return
    print("%d commit(s) pending, oldest first:\n" % len(shown))
    for e in shown:
        print("%s  %s" % (e["short"], e["subject"]))
        for cat in CATEGORIES:
            fs = e["files"][cat]
            if fs:
                more = "" if len(fs) <= 4 else ", +%d more" % (len(fs) - 4)
                print("    %-24s %s%s" % (CATEGORY_TEXT[cat] + ":", ", ".join(fs[:4]), more))
        print("    -> %s" % e["command"])
        if e["action"] == "port":
            print("       then add the trailer:  Ported-From: %s" % e["sha"])
        print()
    skipped = len(pending) - len(shown)
    if skipped:
        print("(%d master-only commit(s) hidden; --all shows them.)" % skipped)


if __name__ == "__main__":
    main()

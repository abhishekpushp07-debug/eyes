#!/usr/bin/env python3
"""Run from the extracted Studio package with Python 3.10+ and Git."""
import argparse
import csv
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
PLAN = json.loads((ROOT / "assignment.json").read_text(encoding="utf-8"))
REF = PLAN["branch"]
BASE = PLAN["base"]
TEAM = PLAN["team"]
REMOTE = "https://github.com/abhishekpushp07-debug/eyes.git"
TASKS = {x["id"]: x for x in PLAN["pockets"]}
BRANCHES = PLAN["all_branches"]
UPSTREAM = sorted(team for team in BRANCHES if team < TEAM)
LEDGER = "docs/ledger.csv"


def require(test, message):
    if not test:
        raise SystemExit(message)


def git(repo, *args, capture=True):
    result = subprocess.run(["git", *args], cwd=repo, encoding="utf-8", errors="replace",
                            stdout=subprocess.PIPE if capture else None)
    require(result.returncode == 0, "Git failed while running " + args[0])
    return result.stdout


def ancestor(repo, older, newer):
    result = subprocess.run(["git", "merge-base", "--is-ancestor", older, newer], cwd=repo)
    require(result.returncode in (0, 1), "Cannot check Git history. Use a full clone.")
    return result.returncode == 0


def verify():
    for line in (ROOT / "SHA256SUMS").read_text(encoding="utf-8").splitlines():
        sha, name = line.split("  ", 1)
        require(hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == sha, "Bad digest " + name)
    require(len(TASKS) == len(PLAN["pockets"]) == 150, "Expected 150 unique pockets")
    require(REF == BRANCHES[TEAM], "Branch differs from team assignment")
    print("Assignment and package verified", REF, len(TASKS))


def restore(repo):
    require((repo / ".git").exists(), "Use a separate Git clone")
    require(ancestor(repo, BASE, "HEAD"), "Clone does not descend from the package base")
    tracked = {p.casefold() for p in git(repo, "ls-files", "-z").split("\0")}
    with ZipFile(ROOT / "private-inputs.zip") as z:
        names = z.namelist()
        # Check the entire archive before installing any file.
        for name in names:
            path = repo / name
            parts = name.casefold().split("/")
            require(not {"", ".", "..", ".git", "builders"}.intersection(parts)
                    and "\\" not in name and ":" not in name and path.resolve().is_relative_to(repo)
                    and not path.is_symlink(), "Unsafe input " + name)
            require(name.casefold() not in tracked, "Private input is tracked " + name)
            if path.exists():
                require(path.is_file() and path.read_bytes() == z.read(name), "Existing input differs " + name)
        exclude = Path(git(repo, "rev-parse", "--git-path", "info/exclude").strip())
        if not exclude.is_absolute():
            exclude = repo / exclude
        exclude.parent.mkdir(parents=True, exist_ok=True)
        old = exclude.read_text(encoding="utf-8", errors="replace") if exclude.exists() else ""
        extra = sorted({"/" + name for name in names} - set(old.splitlines()))
        if extra:
            with exclude.open("a", encoding="utf-8", newline="\n") as f:
                f.write("\n" + "\n".join(extra) + "\n")
        for name in names:
            path = repo / name
            if not path.exists():
                path.parent.mkdir(parents=True, exist_ok=True)
                with path.open("xb") as f:
                    f.write(z.read(name))
    print("Local inputs", len(names), "in", repo)


def ledger(repo, revision):
    text = git(repo, "show", revision + ":" + LEDGER)
    rows = list(csv.DictReader(io.StringIO(text, newline="")))
    index = {row["id"]: row for row in rows}
    require(len(index) == len(rows), "Duplicate ledger ID at " + revision[:12])
    return index


def completed(rows):
    return {key for key, row in rows.items() if row["status"] in ("done", "pending-device")}


def fetched(repo):
    lines = git(repo, "for-each-ref", "--format=%(refname) %(objectname)", "refs/remotes/origin/")
    refs = dict(line.split() for line in lines.splitlines())
    tips = {}
    for team in UPSTREAM + [TEAM]:
        sha = refs.get("refs/remotes/origin/" + BRANCHES[team])
        if sha and ancestor(repo, BASE, sha):
            tips[team] = sha
    return tips


def status(repo):
    head = git(repo, "rev-parse", "HEAD").strip()
    done = completed(ledger(repo, head))
    unfinished = [k for k in TASKS if k not in done]
    ready = [k for k in unfinished if set(TASKS[k]["deps"]) <= done]
    needs = {d for k in unfinished for d in TASKS[k]["deps"] if d not in TASKS and d not in done}
    print("Integrated HEAD", head[:12], "assigned", len(TASKS), "done or pending-device", len(TASKS)-len(unfinished))
    print("First eligible pockets", " ".join(ready[:12]) or "(see dependencies.csv)")
    print("Unmet external prerequisites", len(needs), " ".join(sorted(needs)[:18]))
    tips = fetched(repo)
    for team in UPSTREAM + [TEAM]:
        tip = tips.get(team)
        if not tip:
            print("No compatible fetched tip for", BRANCHES[team])
            continue
        if ancestor(repo, tip, head):
            print("Already integrated", BRANCHES[team], tip[:12])
            continue
        available = needs & completed(ledger(repo, tip))
        print("Fetched only", BRANCHES[team], tip[:12], "can satisfy", len(available),
              "still unmet", len(needs - available), " ".join(sorted(available)[:18]))
        if ancestor(repo, head, tip):
            print("After review, fast-forward with the ff action and --team", team)
        else:
            print("Histories diverged. Review and integrate manually on", REF)


def origin(repo):
    for flags in ([], ["--push"]):
        urls = git(repo, "remote", "get-url", "--all", *flags, "origin").splitlines()
        require(urls == [REMOTE], "Expected a single origin URL " + REMOTE)


def clean_branch(repo):
    require(git(repo, "branch", "--show-current").strip() == REF, "Switch to " + REF + " first")
    require(not git(repo, "status", "--porcelain", "--untracked-files=all").strip(),
            "Save changes and review the worktree first")
    require(ancestor(repo, BASE, "HEAD"), "Branch does not descend from the package base")


def inspect_paths(repo, revision):
    with ZipFile(ROOT / "private-inputs.zip") as z:
        private = {p.casefold() for p in z.namelist()}
    # Split merges by parent and report both sides of moves. This also catches files removed later.
    changes = git(repo, "log", "--root", "-m", "--no-renames", "--format=", "--name-only",
                  "-z", BASE + ".." + revision)
    for path in set(changes.split("\0")):
        name = path.replace("\\", "/").casefold()
        require(name not in private and "builders" not in name.split("/")
                and not (name.startswith("titles/") and name.endswith(".txt"))
                and not name.startswith(("titles/_fixtures/golden/", "tools/reference/"))
                and not re.fullmatch(r"docs/book1/phase-\d+\.md", name),
                "Private file in history " + path)


def inspect(repo, revision, tips):
    inspect_paths(repo, revision)
    rows = ledger(repo, revision)
    # Only earlier teams' compatible origin refs can vouch for imported work.
    upstream = [tips[t] for t in UPSTREAM if t in tips]
    history_range = BASE + ".." + revision
    local = set(git(repo, "rev-list", history_range, "--not", *upstream).splitlines())
    # A later upstream tip can contain our own commits too. Still verify every assigned pocket.
    commits = git(repo, "log", "--format=%H %P%x09%s", history_range)
    owned = set()
    for line in commits.splitlines():
        history, subject = line.split("\t", 1)
        sha, *parents = history.split()
        key = subject.split(":", 1)[0]
        if sha not in local and key not in TASKS:
            continue
        if len(parents) > 1:
            # Integration merges may bring in upstream history. All paths were checked above.
            require(all(any(ancestor(repo, parent, tip) for tip in upstream) for parent in parents[1:]),
                    "Unverified merge parents at " + sha[:12] + ". Fetch upstream first.")
            continue
        require(key in TASKS, "Unassigned commit " + sha[:12] + ". Fetch verified upstream history first.")
        require(key not in owned, "Multiple commits for " + key)
        owned.add(key)
        require(subject == key + ": " + TASKS[key]["title"], "Subject mismatch " + key)
        row = rows.get(key)
        require(row and re.search(r"[0-9]", row["checks"]), "Missing numeric row " + key)
        paths = git(repo, "diff-tree", "--no-commit-id", "--name-only", "-r", "-z", sha).split("\0")
        require(LEDGER in paths, "Missing ledger change in " + key)
        if row["status"] == "blocked":
            git(repo, "cat-file", "-e", revision + ":docs/blockers/" + key + ".md")
    require(owned == set(rows).intersection(TASKS), "Assigned ledger rows and pocket commits disagree")
    print("Team commits verified", len(owned))


def fetch(repo):
    origin(repo)
    git(repo, "fetch", "--prune", "--no-tags", "origin",
        "refs/heads/studio/*:refs/remotes/origin/studio/*", capture=False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["verify", "setup", "restore", "status", "check", "fetch", "ff", "publish"])
    parser.add_argument("directory", nargs="?", default=str(ROOT / "eyes"))
    parser.add_argument("--team", choices=UPSTREAM + [TEAM], help="reviewed fetched branch for ff")
    a = parser.parse_args()
    if (a.action == "ff") != bool(a.team):
        parser.error("Use --team only with ff and always specify the reviewed team")
    verify()
    repo = Path(a.directory).resolve()
    if a.action == "verify":
        return
    if a.action == "setup":
        require(not repo.exists(), "Choose a new destination. Existing work will never be replaced.")
        git(ROOT, "clone", "-q", "-b", "main", str(ROOT / "base.bundle"), str(repo))
        require(git(repo, "rev-parse", "HEAD").strip() == BASE, "Unexpected base")
        git(repo, "remote", "set-url", "origin", REMOTE)
        git(repo, "switch", "-q", "-c", REF)
        restore(repo)
    elif a.action == "restore":
        restore(repo)
        return
    elif a.action == "fetch":
        fetch(repo)
    elif a.action != "status":
        clean_branch(repo)
        origin(repo)
        if a.action == "publish":
            fetch(repo)
        tips = fetched(repo)
        head = git(repo, "rev-parse", "HEAD").strip()
        if a.action == "ff":
            tip = tips.get(a.team)
            require(tip, "Fetch a compatible " + BRANCHES[a.team] + " first")
            require(ancestor(repo, head, tip), "Cannot fast-forward. Preserve local commits and review the histories.")
            inspect(repo, tip, tips)
            git(repo, "merge", "--ff-only", "--no-overwrite-ignore", tip, capture=False)
        else:
            inspect(repo, head, tips)
            if a.action == "publish":
                require(TEAM in tips and ancestor(repo, tips[TEAM], head),
                        "Expected an existing team branch with no outstanding remote commits")
                destination = "refs/heads/" + REF
                git(repo, "push", "origin", head + ":" + destination, capture=False)
                result = git(repo, "ls-remote", "origin", destination).split()
                require(result == [head, destination], "Remote head differs. Recheck before reporting.")
                print("Remote head", head)
    status(repo)


if __name__ == "__main__":
    main()

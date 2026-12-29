#!/usr/bin/env python3
"""What the keeper of the join reads before every round.  join.py   (it fetches first)

One block a crew: what the hand page says under JOIN, the commits that book3/joined does not have, and every file that
CONTRACT.md section 5 gives to somebody else."""
import re, subprocess, sys

OWNERS = [(r"script/model/.*/(Target|TimeTargets)\.kt|engine/.*/(World|Session|Save|Selectors|Attention|Revealed|ResolveTool|ArgumentView|"
           r"VisibleToolOptions|TargetMatch)[A-Za-z]*\.kt|kernel/.*/Problem\.kt|ui/phone/.*/(StoryPhone|PhoneInstallation|InstalledRoutes|"
           r"AppPlugin|SurfacePlugin|InstalledSurfaces)\.kt", "s02"),
          (r"script/compiler/.*/(BindingFile|Binder|TargetBinding|Lowering|CheckedSeason|TitleWalker|ManifestReader)\.kt|script/model/.*/Direction\.kt|"
           r"build-logic/.*/StudioTitlePackPlugin\.kt|script/cli/", "s01"),
          (r"settings\.gradle\.kts|docs/architecture/modules\.toml|build-logic/|config/|app/build\.gradle\.kts|app/.*/(PluginWiring|AppGraph)\.kt|"
           r"docs/seams\.|.*\.api$|docs/engine-api\.md|script/model/.*/words/Words[^/]*\.kt", "s11"),
          (r"media/.*/bench/", "s08"), (r"media/", "s04"), (r"render/scene3d/", "s13"), (r"render/fx/", "s07"),
          (r"engine/.*/director/", "s10"), (r"apps/files/.*/paper/|surfaces/.*/compare/", "s07"), (r"apps/files/", "s06"),
          (r"surfaces/.*/cross/", "s14"), (r"surfaces/.*/clock/", "s12"),
          (r"docs/book3/(README|CONTRACT|CREWS|NEEDS|DECISIONS|POCKET)\.md|docs/book3/plan\.txt", "cto"),
          (r"titles/tareekh/|.*builders/|docs/ledger\.csv|docs/book1/", "nobody")]


def git(*a):
    r = subprocess.run(["git", *a], capture_output=True, text=True)
    return r.stdout.strip() if r.returncode == 0 else ""


def owner(path):
    return next((who for pattern, who in OWNERS if re.match(pattern, path)), None)


git("fetch", "-q", "origin")
JOINED = "origin/book3/joined"
for n in range(1, 16):
    crew = f"s{n:02}"
    ref = f"origin/book3/{crew}"
    page = git("show", f"{ref}:docs/book3/hand/{crew}.md")
    if not page:
        print(f"{crew}: no hand page"); continue
    said = [l.strip()[:200] for l in page.splitlines() if re.match(r"\W*JOIN\b", l)]
    ahead = git("log", "--no-merges", "--format=%h %s", f"{JOINED}..{ref}").splitlines()
    ahead = [l for l in ahead if not re.search(r"hand page|page: ", l)]
    print(f"{crew} {git('log', '-1', '--format=%h', ref)} | {len(ahead)} not joined | {' / '.join(said) or 'no JOIN line'}")
    if not ahead:
        continue
    for line in ahead[:12] if "-v" in sys.argv else []:
        print("     ", line[:150])
    files = git("diff", "--name-only", f"{JOINED}...{ref}").splitlines()
    foreign = [(owner(f), f) for f in files if owner(f) not in (None, crew)]
    # A file that a crew only carries because it merged the owner's branch is the owner's work, some commits old at most.
    touched = set(git("log", "--no-merges", "--format=", "--name-only", f"{JOINED}..{ref}",
                      *(f"^origin/book3/s{o:02}" for o in range(1, 16) if o != n)).splitlines())
    foreign = [(who, f) for who, f in foreign if f in touched]
    for who, f in foreign:
        print(f"      ! {f} belongs to {who}")

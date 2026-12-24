# Studio private working copy

This repository contains unreleased title material. Keep the repository private. Do not push this tree or any of its new commits to the public Eyes repository.

## Restore on another computer

A normal Git checkout includes the source, original local project inputs, reference artwork and compiler fixtures. The current branch stores actual Git blobs. The older commits retain their original attributes and do not contain LFS pointers. To restore a local backup, run the following commands with Git and Python 3 installed.

```sh
git clone --branch main studio.bundle studio
cd studio
python3 .studio/publish.py --audit
```

The Android build still needs the project SDK and JDK 21. Keep your local SDK settings, environment files and signing keys outside version control. The private snapshot preserves unfinished work and does not represent a release build.

## Where to find the work

- `docs/ledger.csv` contains the original 450 rows through Session C and 150 additional Session D rows. Phase 13 is absent at this checkpoint.
- `session-c/` holds the private handoff with its original checksums. Its references to Eyes describe the historical public checkpoint. It also contains the separate mini media and partial binding overlays. Apply these only to disposable test copies. They are not a substitute for an approved complete title binding.
- `session-c-assignment/` retains the original task descriptions, indexes and package helper for historical context. The helper belongs to the original package, points to the public repository and must not be used to publish this private checkout.
- `session-c-experiments/` keeps unmerged source and isolated probes. `session-c-phone/` contains the 27 native synthetic phone frames from the verified checkpoint.
- The published work from each team is an ancestor of this private main. `source-refs.tsv` lists the original branch tips. The separate local rehearsal worktrees, caches, SDK, generated build products, raw logs, credentials and duplicate package archives are omitted.

## Phase publishing

The only approved push destination for this checkout is private `abhishekpushp07-debug/studio` on `main`. After completing and reviewing a phase, confirm its gate and ledger, then run `python3 .studio/publish.py` on the clean main branch. The script uses the connected GitHub CLI to confirm the repository owner and visibility and verifies the pushed commit. It will stop on divergence. Preserve any remote work through reviewed integration.

The originating workspace also has a local post-commit hook for a phase gate newly marked done. Git does not copy hooks when cloning. A failed push leaves the commit available locally for a later retry. The original Eyes branch and Session A's final integration are separate.

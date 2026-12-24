# Eyes project snapshot

This development snapshot was previously published publicly. Check the current repository visibility on GitHub before publishing changes. It includes story sources, design documents, test inputs and unfinished work. Older handoff records describe the original restricted staging environment and its publication policy. The current remote for reviewed work is `abhishekpushp07-debug/eyes`.

## Restore on another computer

```sh
git clone --branch main https://github.com/abhishekpushp07-debug/eyes.git
cd eyes
python3 .studio/publish.py --audit
```

The checkout uses ordinary Git files. No Git LFS installation is needed. The original history retains its historical attributes. For Android builds use the project SDK and JDK 21. Keep local SDK settings, environment files, credentials and signing keys outside version control.

## Where to find the work

- `docs/ledger.csv` covers all 625 pockets. A row can be blocked or pending real-device checks.
- [Session B](session-b/README.md) contains the Phase 12 kit, Phase 13 host and verification instructions. The complete branch history is available in this repository.
- `session-c/` holds the original handoff with its original checksums. Its references to Eyes describe the historical public checkpoint. It also contains the separate mini media and partial binding overlays. Apply these only to disposable test copies. They are not a substitute for an approved complete title binding.
- `session-c-assignment/` retains the original task descriptions, indexes and package helper for historical context. The helper belongs to the original package, points to the public repository and is only for use with the matching original session package.
- `session-c-experiments/` keeps unmerged source and isolated probes. `session-c-phone/` contains the 27 native synthetic phone frames from the verified checkpoint.
- The published work from each team is an ancestor of main. `source-refs.tsv` lists the source branch tips at the time of the snapshot. The separate local rehearsal worktrees, caches, SDK, generated build products, raw logs, credentials and duplicate package archives are omitted.

## Phase publishing

Publish reviewed phases to `main` on `abhishekpushp07-debug/eyes`. Verify the gate and ledger and review the outgoing history for sensitive files. Use a clean checkout and authenticate the GitHub CLI.

- For a private Eyes repository, run `python3 .studio/publish.py --expect-private`.
- For a public Eyes repository, run `python3 .studio/publish.py`.

Both modes verify the same GitHub repository ID, exact URL, expected visibility and push access. The helper checks fast-forward eligibility and verifies the remote commit after pushing. It never changes repository visibility.

The originating workspace has a local post-commit hook for a newly completed phase gate. Git does not copy local hooks on clone. If a push fails, preserve the local commit and reconcile any remote changes before retrying.

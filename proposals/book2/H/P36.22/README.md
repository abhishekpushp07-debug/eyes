# Art status

Call `ArtStatus.run` with `art status [--episode N] [--release]`, the complete P36.16
season budget, one resolved picture per episode and asset ID, and separate text and
JSON writers. Include empty episodes. Use a fresh build-only JSON file and publish it
only after both writers close successfully. Never forward either report to a pack.

Supply release findings even in development. Merge all uses, languages and bound
pair IDs. Report missing alt only when required, missing regions only for bound
targets and owner approvals only for the named placeholder. Missing depth is
informational. Budget fixes identify the largest asset. The episode filter limits
details while the exit code and problem total cover the whole season.

For each present picture set `sourcePath` to its measured image path. Use null
when there is no file. In the compiler, after P36.03 checked the entire season,
project `images.associate { it.path to findings[it.path]?.issue?.name }` from the
same inventory. Pass this as `provenance`. Null values mean checked and clear.
Missing, extra or unknown results invalidate the input. A missing sidecar blocks
release. Invalid fields or a stale checksum also fail development. Keep raw
sidecars and credit details out of the report.

Set `pairIds` on both members. Pass fresh P36.11 exit codes in `pairExits` keyed
by `episode to pairId` for the same files and regions. Omit unrun checks. Exit 0
clears a pair and 1 reports a checked mismatch. Both mismatched and unchecked
pairs block release. Malformed member counts, tool errors and results without
two present members also fail development. Count a pair once per episode against its first asset by ID.
The caller must invalidate results when either file or the binding changes.

Synthetic tests leave CLI registration, compiler and approvals adapters, actual owed
list parity, Phase 50 ingestion and the legacy aggregate cap unresolved.

Run from the isolated workspace with its Kotlin/JUnit harness.

```bash
base=proposals/book2/H
bash test.sh "$base"/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt \
    "$base"/P36.22/src/*/kotlin/studio/script/cli/*.kt
```

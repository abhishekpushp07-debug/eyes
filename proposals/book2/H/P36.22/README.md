# Art status

Call `ArtStatus.run` with `art status [--episode N] [--release]`, the complete P36.16
season budget, one resolved picture per episode and asset ID, and separate text and
JSON writers. Include empty episodes. Use a fresh build-only JSON file and publish it
only after both writers close successfully. Never forward either report to a pack.

Supply release findings even in development. Merge all uses, languages and pending pair
IDs. Report missing alt only when required, missing regions only for bound targets and
owner approvals only for the named placeholder. Missing depth is informational. This
draft treats an unchecked pair as one release problem per episode, naming its first
asset alphabetically. Budget fixes identify the largest asset. The episode filter
limits details while the exit code and problem total cover the whole season.

Synthetic tests leave CLI registration, compiler and approvals adapters, actual owed
list parity, Phase 50 ingestion and the legacy aggregate cap unresolved.

Run from the isolated workspace with its Kotlin/JUnit harness.

```bash
base=proposals/book2/H
bash test.sh "$base"/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt \
    "$base"/P36.22/src/*/kotlin/studio/script/cli/*.kt
```

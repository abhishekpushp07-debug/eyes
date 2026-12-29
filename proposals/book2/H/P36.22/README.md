# Art status

Call `ArtStatus.run` with `art status [--episode N] [--release]`, the complete
season inventory, one resolved picture per episode and asset ID, and separate
text and JSON writers. Include empty episodes. Use a fresh build-only JSON file
and publish it only after both writers close successfully. Keep both reports out of packs.

Supply release findings even in development. Merge all uses, languages and bound
pair IDs. Report missing alt only when required, missing regions only for bound
targets and owner approvals only for the named placeholder. Missing depth is
informational. Budget fixes identify the largest asset. The episode filter limits
details while the exit code and problem total cover the whole season.

Pass measured `MediaBudget.Asset` lists as `files` before P36.16 deduplicates
identical blobs. Each episode's image paths and lowercase SHA-256 digests must
match the resolved picture sources exactly. Shared bytes count once per episode.
Every path still needs its own provenance check. Use `Source(path, sha256)` for
present pictures and any file-backed placeholders. Use null for absent files.

Run P36.03 over the same staged images. For each image, map its checked
`Source` to `findings[image.path]?.issue?.name` in `provenance`. A null value
means checked and clear. Missing, stale or unknown results invalidate the input.
A missing sidecar blocks release. Invalid fields or a stale checksum also fail
development. Rerun when a sidecar changes, even if the image is unchanged.

For each pair ID set `PairUse` on both pictures, one earlier and one later.
Hash the exact art block bytes for P36.11. Record `PairResult` at check time
with both ordered IDs and sources, the block digest and exit code. Key results
by `episode to pairId`. Omit unrun checks. Exit 0 clears a matching pair and 1
reports a checked mismatch. Mismatched and unchecked pairs block release.
Invalid roles, stale results, tool errors and results without two present members
also fail development. Count each pair once per episode against its first asset
by ID. The caller must supply fresh measurements and rerun after tool changes.

Synthetic tests leave CLI registration, compiler and P36.19 approvals adapters,
actual owed list parity, Phase 50 ingestion and the legacy aggregate cap unresolved.

Run from the isolated workspace with its Kotlin/JUnit harness.

```bash
base=proposals/book2/H
bash test.sh "$base"/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt \
    "$base"/P36.22/src/*/kotlin/studio/script/cli/*.kt
```

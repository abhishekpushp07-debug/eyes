# P49.23 · In-memory handoff index

Run `bash K/P49.23/run.sh lib build-index` from the checkpoint with a fresh output path.
In a checkout use `proposals/book2/K` for `K`. Supply Bash, JDK 17+ and existing Kotlin
2.5.0 and JUnit 4.13.2 jars with their supporting jars. Main and friend tests compile separately.

Only `--to writer` and `--to builder` select an index. Use opaque synthetic IDs. No paths,
content, output sink or archive. Null means unavailable. Counts derive from sorted ID lists.
Eight local JVM tests exercise the proposal.

- Enroll before reads. Pin one authorized immutable revision of one subject with one serialized
  owner. Use a fresh identity per occurrence. Retire it permanently on loss or change, including
  edits later undone. Return false from current on loss. Drop the index before any further use.
- Supply independent complete expected inventories and collected lists for that occurrence.
  A missing batch fails even for an empty category. Keep duplicates until validation. Namespace
  IDs by kind. Use one combined voice and sound list. Include every outstanding item, even if
  an exception permits release. P49.15 status summaries cannot supply those inventories.
- For the writer, ART expects the exact P36.19 missing ledger. Resolve the P31.20 paper scans
  to its IDs and owed writing to writing IDs before indexing. Both paper sources are required
  subsets. A shared scan counts once. Pace and storyboards each need the full episode inventory.
- For the builder, require changed script IDs, answer IDs and one last-tag ID. Compare against
  a separately supplied P49.14 result tied to the same tag and occurrence. Preserve the explicit
  season-break flag. Status zero cannot clear it. No signature or permission is inferred.

Open P49.14, P49.15, P31.20 and P36.19 adapters, enrollment, actual data and approval evidence,
mini, CLI, dated private archive, tracked-tree refusal and release checks. Rejecting extra arguments
does not prove filesystem safety. No title, archive, integration, ledger or formal acceptance.
Keep F0 inventory and enrollment, H3 recovery and dispatch holds, P25.25, Book 1 owner GO,
approved immutable P26.01, P26.25, CAST-01, LOG_ROW, level 0, 2D fallback, independent P35/P42
reviews, P42.25 GO, chapter holds and P50 owner GO.

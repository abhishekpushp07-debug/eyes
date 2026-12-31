# P49.14 · What a change means for players

Run `bash K/P49.14/run.sh lib build-diff /path/to/reference` with a fresh output path.
Use proposals/book2/K in a checkout. Supply JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2
jars and reference 5318a2bce38e7d2a08aaed51390d89613e977155. The runner checks both source
hashes, keeps the P06.21 classifier without its file reader, and builds StructureHash over
synthetic IR signatures. Its local envelope compares the complete shape string directly.
It checks the P49.23 Handoff.kt hash and compiles that file only in the test module.

Pass `--since <revision>` after the verb and a local line sink. The host must resolve an
authorized revision name, enroll before reads and supply stable, verified baseline and
current snapshots of one title together. Return null on missing, stale or incomplete input.
Status 2 means usage, 1 missing or invalid evidence, 0 a report, even for a season break.

- Supply all episodes, text keys, stale locales and asset byte counts. For a changed key,
  supply only the extractor's one-to-one match within the same scope. Unpaired keys appear
  as additions and removals. Compare text keys, locale IDs and asset IDs by exact spelling
  even with case-insensitive collections. Normalize locale IDs upstream if needed.
  Supply staleIn evidence for each key at each endpoint. Report only newly stale locales
  against the matched predecessor or the unchanged key in that scope. Use opaque ASCII
  identifiers without spaces. No story text enters output.
- Same-season later readers in either revision count. Renames report the lost ID without
  guessing its successor. Position-only breaks still require signature. TEXT follows P06.21
  and can include retiming. Deleting a producer reports both the deletion and any break.
  The final list omits unchanged episodes and asset reductions.

For the synthetic builder check, call `project(tag, baseline, current)` inside the serialized
P49.23 diff read. Independently pin the authorized last tag and both distinct revision
objects before enrollment. Set the baseline tag and each snapshot's occurrence to match.
Keep both occurrences live throughout collection and discard on loss. The projection checks
identities and tag on a single resolution. The host owns enrollment, liveness and retirement.

- Keep each list repeatable in its own order. Capture the two endpoints once for all
  comparisons, including operations, nested choices, proof targets, flag terms, stale
  locales and asset sizes. Recheck the values and counts after classification. A
  disagreement discards the whole report and projection. The second observation only
  vetoes a result. Keep both sources immutable throughout. Retire on any change, even
  when undone or after the last observation. Real pack validation remains upstream.
- For a minimal reproduction, let episode one grant a pin used by episode two. Keep
  script versions equal. On the current side supply a one-item operation list yielding
  Grant on its first read and Enter on its next read. The projection must be null and
  the command must return 1 with no lines. Stable Enter requires a signature.
  The P49.15 Doctor and P49.23 builder use the same typed comparison.
- Supply one Script per episode in both revisions. Give it a unique opaque ID and stable
  nonblank version for the exact source contents. The tag and script IDs use the builder's
  `[a-z0-9][a-z0-9-]{0,47}` format. No paths or source text.
- The sorted changedScripts list includes additions, removals, moves between episode slots
  and version changes. A replacement with a new ID includes both IDs. Keep removedScripts as
  explicit deletion metadata. Pass both lists in the same P49.23 CHANGED_SCRIPTS batch.
  The independent expected and collected batches must also identify deletions.
  Only the checked payloadScripts list identifies current scripts to collect. A null
  list blocks collection. An empty list still requires complete source evidence.
- Compare just the pinned endpoints. A script deleted at one tag and restored since
  that tag belongs in the payload. Comparing equal endpoints alone cannot show an
  intervening deletion.
- The generated report and seasonBreak refer to the compiled revisions. Source edits can
  leave packs equal. A binding change can affect a pack while the script stays unchanged.
  Never infer changed script IDs or permission from the report or the exit code.

Twenty-four synthetic JVM tests, including eight builder subsets within one test. The two
re-add checks replace an episode between list traversals or during title reporting.
An invalidated iterator stops both commands without emitting a partial report. P49.02
capture, P06.21 real pack reads, P42.05 matching, trusted revision and source resolution,
archive handling, CLI registration, Gradle and release checks remain open. Preserve F0
inventory and enrollment, H3 recovery and dispatch, CAST-01, LOG_ROW, level 0, 2D fallback,
P25.25, owner GO, approved immutable P26.01, P26.25, independent P35 and P42 reviews,
P42.25 GO and P50 owner GO.
No title, approval, integration or ledger evidence.

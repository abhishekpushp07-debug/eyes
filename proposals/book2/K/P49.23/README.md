# P49.23 · Handoff index and destination checks

Run `bash K/P49.23/run.sh lib build-index /path/to/reference` from the checkpoint with a fresh output path.
In a checkout use `proposals/book2/K` for `K`. Supply Bash, JDK 17+ and existing Kotlin
2.5.0 and JUnit 4.13.2 jars with their supporting jars. Main and friend tests compile separately.

Supply adjacent P49.12, P49.14 and P49.15 with technical reference 5318a2bce38e7d2a08aaed51390d89613e977155.
Their synthetic preflight runs before these tests. For builder inventory review call
`builderHandoff(title, current, preflight, inventory)`. The bare index checks inventories alone.
Keep destination inspection separate. The review never checks or authorizes a destination.

Reproduce with an unchanged pair of script IDs and versions. Remove a pin consumed by the second
episode. Doctor warns and still exits zero. A builder claiming no break must get null.
A matching break retains signatureWarning. An unrelated advisory stays nonblocking.
Doctor and the typed projection must agree. The exact pinned signature line can veto a conflicting
projection, never authorize one. Doctor passes its single typed comparison to the builder.
For a stable pin grant or removal the source operation is read once for capture and once
to check stability. If Grant turns into Enter on the second observation, preflight fails
before inventory collection. No report is recomputed to recover a missing comparison.
Missing or mismatched deletion evidence, changed lists or a failed check block review.
Resolve both revisions once with immutable nested data. Keep P49.15 current() bound to actual
witnessed generations as in P49.24. Recheck through final inventory review, including a same-length
source edit with its timestamp restored. This test uses synthetic bytes. Keep the owner serialized,
retire on every loss and discard on any later change. No index grants permission to sign or dispatch.

Only `--to writer` and `--to builder` select an index. Use opaque synthetic IDs. Null means
unavailable. Counts derive from sorted ID lists. Fifty local JVM tests use temporary
directories on a filesystem with symbolic links and stable file keys. No archive is written to disk.

Call `handoff.writerInventory(destination)` for a synthetic in-memory ZIP preview.
It checks the writer destination and captures the validated index once. The first entry,
`index.tsv`, names each file and gives its row count. The eight writer lists follow in kind order,
including empty files. Entry names use lowercase kind names with a .txt suffix. Each sorted ID
occupies one UTF-8 line with an LF ending. IDs stay opaque and use the existing ASCII grammar.
Entry timestamps use local midnight on the supplied date. The preview contains no payloads,
grants no permission to write and must be discarded on later loss of the pin.

The writer preview also checks for a second checkout on the build side of the directory split.
A .git directory, file or dangling link in the build directory or a parent below the first shared
ancestor blocks enrollment. The check requires observed absence, never reads metadata contents
and runs again at inventory witness checks. A marker or read failure seen then retires the pin.
The bare index and builder review retain their original scope. The check cannot establish tracked
status or detect a transient marker removed between observations. The host must still exclude
tracked shared ancestors, redirected Git directories and changes between observations.

- Pass a Destination to index for read-only checks before enrollment and throughout collection.
  Omit it for inventory alone. Supply the canonical checkout root and an independently
  authorized private build directory outside it, both existing and absolute. Keep the
  trees disjoint. Use exactly `handoff-writer-YYYY-MM-DD.zip` or `handoff-builder-YYYY-MM-DD.zip`
  directly in the build directory for the supplied date. Existing entries, including dangling
  links, fail. The check compares directory identities and rejects noncanonical paths.
  An invalid initial destination stops before enrollment. After enrollment starts, recheck
  both directories and target absence after each provider callback, including getters,
  lazy iterator operations and null returns. A failed check retires the occurrence before
  another callback can undo the change. Restoring the old path cannot revive that pin.
- A successful check never authorizes a write. Assume one local checkout, no mount aliases
  and exclusive control of the directories. The host must prove private access and complete
  worktree coverage. Recheck through creation under that control. Snapshots cannot detect
  a replacement reversed inside a callback, file key reuse or concurrent changes between checks.

- Before enrollment, pin one authorized immutable revision independently of the input provider.
  Use one serialized owner and a fresh identity per occurrence. Call retire on loss or change,
  including edits later undone. The draft checks the pin before and after each producer,
  after each list size, iterator, hasNext and next call, and before returning the index. Make
  current() a cheap, repeatable observation. A mismatch, failed current check or exception
  from enrollment or a subsequent read retires the pin. Cancellation and thread interruption
  propagate even if the destination disappears during the failed read.
  A change undone inside one callback is invisible unless the owner calls retire.
  Drop results on later loss. The checks cannot guarantee continuity through later use.
- Supply independent complete expected inventories and collected lists for that occurrence.
  A missing batch fails even for an empty category. Keep duplicates until validation. Namespace
  IDs by kind. Use one combined voice and sound list. Include every outstanding item, even if
  an exception permits release. P49.15 status summaries cannot supply those inventories.
- Each supplied list must be repeatable in its own order. Independent lists may be ordered
  differently. Compare each reused list with its first snapshot by row value. Recheck every
  distinct list after all producers finish, including deletion lists and empty inventories.
  Changes in count, order or values and disagreement between size and iteration retire the pin.
  This replay cannot detect changes to a list after its last check, including changes made by
  a later list probe or the last current() call. The owner must keep inputs immutable and retire
  on any loss. Shared lists cannot establish independent provenance.
- For the writer, pace and storyboards each need the full episode inventory. The synthetic
  fixtures use e1, e2 and so on. Supply independent, revision-pinned artLedger and owedPapers
  batches, including explicit empty batches. The producer must establish complete coverage.
- Use one resolved P36.19 row per episode and asset across all its uses. Mark scan if any
  use is a scan. ART must match every MISSING and PLACEHOLDER row, including approved
  placeholders, with no PRESENT rows. The fixture encodes episode 2 asset a as e2-a.
  Local IDs use lower-case ASCII letters and digits with single hyphen or underscore
  separators. Exhaustive checks cover 16 subsets of four candidate keys.
- Use one synthetic P31.20 row per episode and owed paper. Include the local scan asset ID,
  a distinct writing brief ID, or both. Map a scan within that episode. Two papers can
  share one scan. Supply separate paperScans and paperWriting lists matching the exact
  projections. These must be subsets of outstanding scans and all writing respectively.
  Nine combinations exercise omissions and same-count substitutions. The actual paper
  mapping and independent source adapters remain open.
- For the builder, independently pin the last tag ID and its baseline revision in the current
  Revision before enrollment. Retire the baseline on tag movement, even if later restored.
  Use that exact tag and pair of revision identities for the expected and collected changed
  script lists and the independent synthetic P49.14 diff. The answer IDs belong to the current
  revision. Writers need no baseline. Loss during a builder check retires the whole current
  occurrence, including loss during failed enrollment. Loss before enrollment blocks only
  the builder.
- Supply an explicit changedScripts batch from the same comparison, even if empty. Check its
  IDs against both lists. The tests exercise all 64 pairs of three-script subsets and loss of
  the baseline at all eight checks. A missing binding fails. Preserve the explicit season-break
  flag. Status zero cannot clear it. No signature or permission is inferred.
- Include removedScripts in each CHANGED_SCRIPTS batch, including an explicit empty list
  when there are no deletions. All three sets must agree. A deletion must occur once in the
  changed inventory and once in the deletion list. Tests cover 729 combinations of three
  IDs across the three sources, including absent metadata and same-count substitutions.
  The full change count includes deletions. Keep removedScripts as metadata. Only
  payloadScripts names current scripts to collect. Neither list authorizes a read.
  If all three sources omit deletion evidence, the legacy index is inventory only and
  both lists are null. Block collection in this case. Partial evidence fails the index.
- Three-source tests switch the current revision between IDs, withdraw it during a deletion
  probe and invalidate the baseline during a malformed or aborted deletion read. Collection
  stops at the first observed loss. Writer ledger rows use the same checks.
- The host must establish the actual last tag and map source changes to opaque script IDs.
  P49.14 text reports alone cannot establish that mapping or prove the input revisions.

Open real P49.14, P49.15, P31.20 and P36.19 adapters, enrollment, actual data and approval evidence,
mini, CLI, dated private archive with actual payloads, tracked-tree discovery and release checks.
No title, archive on disk, integration, ledger or formal acceptance.
Keep F0 inventory and enrollment, H3 recovery and dispatch holds, P25.25, Book 1 owner GO,
approved immutable P26.01, P26.25, CAST-01, LOG_ROW, level 0, 2D fallback, independent P35/P42
reviews, P42.25 GO, chapter holds and P50 owner GO.

# Book 1 exit pending · Owner decision pending

## Measured on the D branch

0 complete and 25 blocked. The scoped checks passed
25 JVM cases and 22 Python cases. The counts exclude unrelated regressions
and private staging checks. See the named test classes below.

| Pocket | Status | Verified cases | Test classes |
| --- | --- | ---: | --- |
| P25.01 | blocked | 0 | — |
| P25.02 | blocked | 0 | — |
| P25.03 | blocked | 0 | — |
| P25.04 | blocked | 0 | — |
| P25.05 | blocked | 2 | DisturbancePlanTest |
| P25.06 | blocked | 0 | — |
| P25.07 | blocked | 0 | — |
| P25.08 | blocked | 0 | — |
| P25.09 | blocked | 4 | SizeBudgetTest |
| P25.10 | blocked | 4 | ReleaseManifestAuditTest |
| P25.11 | blocked | 4 | BundleTextScanTest |
| P25.12 | blocked | 2 | A11yAuditTest |
| P25.13 | blocked | 6 | ContactSheetTest |
| P25.14 | blocked | 0 | — |
| P25.15 | blocked | 7 | LocReportTest |
| P25.16 | blocked | 0 | — |
| P25.17 | blocked | 0 | — |
| P25.18 | blocked | 0 | — |
| P25.19 | blocked | 0 | — |
| P25.20 | blocked | 0 | — |
| P25.21 | blocked | 0 | — |
| P25.22 | blocked | 0 | — |
| P25.23 | blocked | 3 | SeamCheckTest |
| P25.24 | blocked | 15 | LedgerAuditTest |
| P25.25 | blocked | 0 | — |

## Pending

Release checks need a combined revision with the real application, approved private inputs, physical phones and an owner decision. No tag or release was created.

## Measured across phases 20–25

The D ledger has 2 completed and 148 blocked pockets.
The six report tables account for 248 scoped JVM cases and 22 Python
cases. EvidenceStringsTest covers the vocabulary and override.
FilesBindingTest and FilesReaderTest cover the file directory.
FileDirectoryInputsTest covers title input discovery. See the phase reports
for the remaining component tests, and the [base audit](ledger-audit.md)
for the incomplete imported ledger.

## Measured budget miss

PackBudgetTest failed the first episode's read-time check on both the
unmodified imported revision and the D compiler and model changes.
Each isolated invocation ran only that class with one Gradle worker.
The unchanged test takes 25 warmups and 25 timed reads per episode.
The limit is below 15 ms. Every size was within 61,440 bytes. The earlier
combined run also missed timings. No threshold was changed.

| Episode | Bytes | Imported median ms | D median ms |
| --- | ---: | ---: | ---: |
| 1 | 18309 | 43.164 | 39.140 |
| 2 | 14985 | 10.390 | 13.960 |
| 3 | 14476 | 11.899 | 12.310 |
| 4 | 17652 | 12.805 | 12.201 |
| 5 | 17434 | 10.911 | 10.859 |
| 6 | 15714 | 11.605 | 8.513 |

The upstream media-header regression also needed three test resources
absent from the imported history. AssetManifestTest and TitleDirectoryTest
passed with locally generated WebP, Opus and glTF samples. The replacement
fixtures are outside this branch. Restore the approved samples for release.

## Pending budgets and decisions

| Budget or decision | Status |
| --- | --- |
| Startup, picker latency, search typing and frame timing | Pending device |
| Memory, battery, thermal behavior and scroll stability | Pending device |
| Renderer fallback, interaction latency and GPU output | Pending device |
| Final compressed download, installation size and runtime audio | Pending integrated build |
| Source coverage, screenshot comparisons, schema and ledger sign-off | Pending integration |
| Art, audio, models, accessibility walkthrough and playtest | Pending owner or reviewer |
| Release identity, distribution and approval | Pending owner |

The [device register](pending-device.md) lists all 18 D obligations. No
physical measurement is inferred from unit tests. Each open item has an
individual blocker note that describes its scope and follow-up options.

## Measured in the isolated title directory
Adding this title required zero Kotlin changes. The isolated demo added five data files. We counted the paths from `git diff --no-index --name-only -- empty-directory titles/demo-two` in a private scratch area. Both packs decoded and matched a repeat build. The engine traversed 3,468 demo states with invariant checks and 1,800 page submissions. Hub, save and solo packaging tests remain open.

Device obligations are still open for P25.06, P25.07, P25.08, P25.12, P25.18, P25.19, P25.20, P25.25.
No phase closure gate ran. For each open item, see its matching file in `docs/blockers/`. The table covers the last phase only.

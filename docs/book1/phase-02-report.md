# Phase 02 · Shared Kotlin kernel

All 25 pockets have host checks. None requires a physical phone.

| Measurement | Observed | Requirement |
| --- | ---: | ---: |
| Kover lines covered | 457/483 (94.617%) | ≥90% |
| Kernel JVM tests | 65 passed | 0 failures |
| Test kit JVM tests | 17 passed | 0 failures |
| Runtime artifacts besides Kotlin stdlib | 0 | 0 |
| Shared API dumps checked | 3 | 3 |
| Kernel public JVM declarations | 521 | review count |
| Branch expressions × flag sets | 60 × 200 | 12,000 |
| Differences from the reference | 0 | 0 |
| UTF-8 input from six complete episodes | 153,462 bytes | all six |
| Median search normalization time | 9.30671 ms | <40 ms |

## Evidence and scope

- `./gradlew :kernel:koverVerify :kernel:koverXmlReport :testkit:test` produced the line and test counts. The report includes 26 missed lines.
- `./gradlew :kernel:dependencies --configuration runtimeClasspath` resolved only `org.jetbrains.kotlin:kotlin-stdlib:2.5.0`. JetBrains annotations remain available at compile time. The module graph also checks the resolved kernel runtime.
- `./gradlew apiCheck` checks the kernel, script model and engine. A temporary public function failed the check. Removing it restored a match without rewriting the dump. The count includes 68 type headers and 453 members, including generated data and value class methods. Count each line whose trimmed text starts with `public `. The unused module marker was removed.
- `FlagExprTest` checks the expression fixture against a direct port of the reference predicate. A second run compared JVM results with the original `holds` function isolated from `tools/reference/ref_sim.py` over 200 seeded flag sets. All 12,000 results matched.
- `./gradlew :kernel:benchmarkFold` reads the episodes once, then uses `Bench.medianMs` in a separate JVM with 12 warmups and 21 measured calls. The result goes to `kernel/build/reports/fold-budget.txt`. This is host timing. It does not predict phone frame time.

## Implementation choices

The story calendar uses 1970-01-01 as its epoch. Tests sample 50 lines per episode for idempotence because the small sample fixture was absent. The Unicode 16 table covers 1,431 code points. Grapheme segmentation uses the host runtime, so newer joined emoji may differ on older phones. The fixture scripts and protected source materials are unchanged.

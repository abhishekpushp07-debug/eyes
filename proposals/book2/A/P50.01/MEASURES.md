# P50.01 · Budget, audit and pending evidence

Use `BetaMeasures.check` with the same fresh `BetaInventory.Snapshot` as the test and placeholder inventory
and `BetaMeasurements.check`. Print the existing two sets of facts followed by `Report.lines`. Fail the task
if any of the three reports failed. Surface `Report.pending` separately. A pending line records outstanding
evidence and contributes no measured success.

The fixed subset adds 27 required facts. The Book 2 budget addendum and the named pocket checks supply the
limits. The two existing campaign budgets remain in `BetaMeasurements`. Keep this subset provisional until
P47.01 and the approved beta TOML specify the complete inventory.

| Facts | Input for each exact key in BetaMeasures.Item |
| --- | --- |
| 12 automated budgets | Largest preview in bytes, daily notification maxima, maximum queued batches and ages, raw retention, frame and recomposition totals at rest, simultaneous decoder peak, longest opening film and two compiler timings |
| 8 device budgets | Warm sound on both tiers, language switch and 12 MB verification on floor, first moving frame and seek on both tiers |
| 1 live check | P43.23 count of the six distinct required delivery screenshots verified by the producer |
| 5 audits | Counts of release outputs, spoiler scan inputs, registered screens, accessible seasons and checked seams, each with zero unresolved findings |
| 1 row count | Exactly 1,250 input rows before any deduplication. This does not perform P50.21 |

Provide a detached list preserving duplicates. Match keys exactly, including the measuring pocket and tier.
Use integer nanoseconds for positive timings and milliseconds for age, retention and film duration. Do not
round down to pass a limit. Both compiler timings have strict upper bounds. A zero film maximum is valid
only after a complete scan found no film. Use the full nine-state idle test. Never default a missing value
to zero. P39.06 counts one arrival per title and three total notifications across titles per day.

Only a trusted adapter may mark a completed, verified result from the selected build and packs `FRESH`.
For audits use the full expected population from an independent manifest, check complete coverage before
emitting the count and include the findings count. The accessibility audit requires four seasons and
counts violations outside approved exceptions. Keep private input, text, screenshots and file names out
of these rows. Use `INVALID` for incomplete, skipped, failed, malformed, stale or unverifiable producer output.
Do not replace measured failures with pending. Accept an explicit matching pending record only for an
eligible device or live key with neither number present. Preserve conflicts. Missing, duplicate, foreign
and unrecognized records fail. This check cannot establish completeness, freshness or proof authenticity.

## Reproduce

From the P50.01 proposal directory use JDK 21 and point LIB to the existing Kotlin 2.5.0 compiler and
runtime, JUnit 4.13.2 and Hamcrest Core 1.3 jars.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src inventory/src measures/src -d build/beta-measures.jar
java -cp "build/beta-measures.jar:$CP" org.junit.runner.JUnitCore studio.buildcheck.BetaMeasuresTest \
  studio.buildcheck.BetaMeasurementsTest studio.buildcheck.BetaInventoryTest
```

## Open checks

Synthetic JVM records only. No actual ledger, audit, campaign, title, asset, device or service was used.
Require full budget and audit coverage, required documents, proof adapters, approved TOML and Gradle task
wiring. Respect H32 P26.02 task and descriptor identity, cancellation and terminal success. Run deletion
and placeholder checks against actual controlled inputs later. Preserve P25.01, P26.02, P43.25 through
P49.25, Book 1 and chapter gates, immutable P26.01, independent P35 and P42 review, CAST-01, LOG_ROW,
2D fallback and P50 owner approval. Neither this check nor the pending states authorize a build.

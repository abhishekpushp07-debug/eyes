# P50.01 · Binding, campaign and boundary measurements

Use `BetaMeasurements.check` alongside the test and placeholder check in this folder. Both consume the same fresh
`BetaInventory.Snapshot` and return the same `Report` type. Concatenate the two fact lists, print one fact per line and
fail if either report failed. Keep pending-device and pending-live for separately eligible checks. Every fact here is
automated and requires evidence.

The fixed list has 22 lines before any unexpected-input diagnostic.

| Lines | Required generated input |
| --- | --- |
| 1 | Selected beta manifest with six distinct lowercase pack content hashes in episode order |
| 6 | One binding report per episode matching its pack, all targets bound, nonempty denominator, zero fallback renderers |
| 4 | P35.16 bound 24,000, P40.17 beginner 6,000, P42.20 language 2,000, P50.04 beta 24,000 |
| 2 | P35.16 and P50.04 measured CI durations in nanoseconds, each positive and strictly below 120 seconds |
| 2 | P50.04 ordered pack hashes equal to the manifest and decision counts of 69 flags set, 18 carried, 31 promises, 0 orphans |
| 7 | Story path, pay, prices, outbound, identifiers, permissions and wake locks, each clean. P46.25 requires eight outbound rows |

## Producer contract

- Load the manifest independently of campaign and binding outputs. Use the canonical content hash from
  `PackEnvelope.hash` in `PackHeader.kt` at 5318a2bc. Each binding report must cover the complete expected target set.
  Preserve counts and duplicates. Reject missing, unreadable or malformed values at the adapter. Never substitute zeros.
- Require the exact started and completed counts, zero faults, zero dead ends and zero other violations. The last
  count includes soft locks and failed season rules, unanswerable questions for P40.17, hash or world-set differences
  for P42.20 and unaccounted branches for P50.04. Supply verified campaign summaries only. Derive P50.04 counts from
  the generated decision ledger in P35.02 order. The bound and beta time limits follow the Book 2 budget addendum.
- Select only the seven P50.01 tasks by their actual task identity. Pass their short names after selection. Use
  `FRESH` only for successful current execution, consistent with H P26.02 `ProducerSwitch.Outcome` at d3886a0f.
  H's `TaskReports` owns Gradle test callbacks, XML freshness and single-use consumption. It does not collect these
  seven task results. No production adapter or cross-module dependency is present here.
- Use detached lists from one invocation. A missing row fails its own fact, as do duplicates and stale rows.
  An unknown episode, campaign or task fails the selection. The report never prints arbitrary input strings.

## Reproduce

From the P50.01 proposal directory on JDK 21, set `LIB` to the absolute directory of the existing compiler and test jars.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin inventory/src -d build/measurements.jar
java -cp "build/measurements.jar:$CP" org.junit.runner.JUnitCore studio.buildcheck.BetaMeasurementsTest
java -cp "build/measurements.jar:$CP" org.junit.runner.JUnitCore studio.buildcheck.BetaInventoryTest
```

## Outstanding

Synthetic inputs only. No season, boundary task, Gradle integration or device check ran. The token cannot prove
producer freshness, full coverage, approved build profile, payload integrity, unique seeds or measured time.
Reconcile the fixed subset with approved beta TOML and the P47.01 budget catalogue. Implement the remaining budgets,
audits, document checks, ledger count and pending states. Verify actual class deletion in scratch and unapproved asset
reporting. Preserve P25.01, P26.02, P43.25 through P49.25, prior and chapter gates, CAST-01, LOG_ROW, 2D fallback,
independent P35 and P42 review and the P50 owner decision. This proposal does not approve a build.

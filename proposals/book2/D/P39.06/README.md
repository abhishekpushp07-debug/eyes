# P39.06 · Interruption budget

Partial synthetic JVM proposal. A post retains its original local day and chosen night. Count a charge once when either the original day or its current-zone projection matches. Preserve both the chosen night and the current quiet interval when checking repeat night posts. This conservative rule can suppress an additional arrival during travel. Hold on missing historical dates.

Pass complete history, current zone and consistent settings to the pure batch decision. Arrivals have priority. Quiet starts the night. A full day or an earlier arrival for this title yields `Drop` even if quiet ends tomorrow. A `Shift` uses no slot.

Keep one fresh `RetainedBudget` outside both restorable copies for the entire simulated run. Only the trusted writer schedules increasing positive IDs and separately authorizes each wake. Pass the currently selected wake, live settings and synthetic clock together on that writer, using `fireDue` for a simultaneous batch. It preserves input order in the answers, runs arrivals first and rechecks each grant after earlier callbacks. Keep settings stable for the batch or withdraw affected wakes synchronously. Repeated IDs in a batch hold and invalidate the presented grants. Use `fire` only for a solitary wake. If a callback throws, the attempted post stays spent and untouched grants still need live selection checks. Withdraw immediately on replacement, opening or loss of authority. Never reconstruct the issuer from snapshots. Missing or mismatched selection consumes a presented live grant at a due wake. Every shift requires fresh authorization. A possible submission spends the slot before calling its exact receiver.

For P39.08 use `scheduleArrival` with the original set time and revision zero. Keep the writer's current
wake outside both copies. On a Shift advance its revision once and use the returned due time. Mirror
each clock/zone/boot/package change with `rearmArrival(current, now, true)` and each early retry with
`false`, before requesting a fresh grant. Use the same clock sample for both layers. Route the callback
to the current attempt by occurrence ID. Compare the full alarm including revision with the writer
before authorization. Withdraw on any disagreement. Never derive a change from a restored alarm.
The ordinary schedule path has no alarm revisions.

Call `retire()` immediately on missing or ambiguous independent history. This permanently revokes outstanding grants and prevents new schedules on that owner. The pure policy drops malformed charge rows' entire batch. It cannot detect omitted rows. Never substitute a fresh empty owner after a loss.

This models in-memory retention only. Loss or rollback of the independent owner, durable recovery, Android and actual dispatch remain unverified.

P39.01 and P39.04 remain dependencies. Book 1 GO, P25.25, P26.01 and P35.25 GO remain required.

Run from this directory with Bash, JDK 21 and `LIB` set to the existing pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" services/core/src ../P39.04/services/core/src/main
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.services.core.NotificationBudgetTest
```

# P39.06 · Interruption budget

Partial synthetic JVM proposal. A post retains its original local day and chosen night. Pending J0 review, count a charge once when either the original day or its current-zone projection matches. Preserve both the chosen night and the current quiet interval when checking repeat night posts. This conservative rule can suppress an additional arrival during travel. Hold on missing historical dates.

Pass complete history, current zone and consistent settings to the pure batch decision. Arrivals have priority. Quiet starts the night. A full day or an earlier arrival for this title yields `Drop` even if quiet ends tomorrow. A `Shift` uses no slot.

Keep one fresh `RetainedBudget` outside both restorable copies for the entire simulated run. Only the trusted writer schedules increasing positive IDs and separately authorizes each wake. Pass the currently selected wake, live settings and synthetic clock together on that writer, arrivals first for ties. Withdraw immediately on replacement, opening or loss of authority. Never reconstruct the issuer from snapshots. Missing or mismatched selection consumes a presented live grant at a due wake. Every shift requires fresh authorization. A possible submission spends the slot before calling its exact receiver.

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

# P39.06 · Interruption budget

Partial JVM proposal. Six inherited tests cover quiet hours, opt-in, title limits and the daily cap. Three new tests cover duplicate shifts in a single batch, changed eligibility at a shifted time and a repeated local hour.

Pass the current zone, complete posting history and consistent settings per title for a simultaneous batch. The night is dated by the start of quiet hours. Arrivals take priority. A full day or an earlier arrival for this title yields `Drop` even if quiet hours end tomorrow. `Shift` consumes no slot. At most one shift per title is returned per batch.

A verdict cannot authorize dispatch. Before acting, the single writer must recheck settings and history and claim an independently retained occurrence outside both restorable copies. Require fresh authorization on a shifted wake. Hold on missing or uncertain authority. This pure calculation cannot detect a rollback of the history or a previously used grant. No alarms or posts are made.

P39.01 and P39.04 remain dependencies. Book 1 GO, P25.25, P26.01 and P35.25 GO remain required.

Run from this directory with Bash, JDK 21 and `LIB` set to the existing pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" services/core/src ../P39.04/services/core/src/main
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.services.core.NotificationBudgetTest
```

# P39.08 · Inexact arrival alarm

Partial synthetic JVM proposal. The serialized host owns one retained registry and notifier outside both
restorable copies. Schedule only trusted new waits with increasing IDs. Never rebuild authority from
a broadcast or snapshots. Use the exact title as the replacement key, carry only the alarm record and
route all exits through opened. Synchronous alarm and channel adapters must be non-reentrant.

Inject CadenceMath.effectiveEnd. At a selected due wake ask the independent P39.06 owner with current
authorization, settings, zone and history. Give it the callback just for this attempt. A post consumes
the wait before P39.07 handoff. Return only a future Shift time, otherwise null. Every shift needs fresh
authority. Re-registration may prompt an earlier budget check. It never changes story eligibility.
Hold on missing ownership, including after a real restart. Retain original and projected travel charges per P39.06.

Use receiveDue for concurrent waits. One authentic due trigger selects the current due records in ID order
at one clock sample. The host submits these and any simultaneous story wakes together to the independently
retained budget. Recheck live authority for every selection and withdraw on change before the next release.
Only return future shifts keyed by the original alarm. The host must discard unconfirmed attempts on
failure. An interrupted batch can lose an unposted notification. Never replay it to infer a successful post.
Use receive only for a solitary wake.
After a drop or failed decision the unused P39.07 projection may stay in memory until the next
schedule or opening for that title. The spent callback cannot publish it.

No services-core import, Android adapter, persisted recovery, real alarm, service, engine, wake lock,
notification or Robolectric proof. P39.07, Book 1 GO, P25.25, P26.01 and P35.25 GO remain open.

Run here with JDK 21 and LIB set to the pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" platform/src ../P39.07/platform/src/main
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.platform.ArrivalAlarmsTest
```

# P39.07 · Notification projection

Partial synthetic JVM proposal. A serialized fake receiver creates its channel on first schedule. The host must keep the release callback inside the independent P39.06 budget owner, withdraw on replacement or opening, and forward every title open. Do not reconstruct a scheduled receiver from saved copies. Inputs include a separately prepared public label. Callbacks for channel creation must be synchronous and non-reentrant.

The platform module has no direct services-core dependency at the technical base. No new edge, actual port implementation, Android channel, messaging layout, tap route, alarm, real post or Robolectric proof. P39.06, P15.17, P13.18 and existing chapter holds remain open.

Run here with JDK 21 and LIB set to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" platform/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.platform.SystemNotifierImplTest
```

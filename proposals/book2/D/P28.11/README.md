# P28.11 · Call layer and status chip

Synthetic JVM proposal. A single shell reads the P28.04 selector on each change. The writer must give it the stable active occurrence ID, including while dialing or connected when the selector exposes no ID. Only ringing can be cross-checked. The director supplies active ring milliseconds. Connected time comes from the selector. Gestures affect only presentation. Ended and idle clear this active overlay.

Six tests cover stacking, back preview and cancellation, chip timing and return, lock and dialog changes, same-contact replacements and outgoing lock. These are shell callbacks. Android rendering, navigation, plugin wiring, real lock-screen and system gestures remain open. P28.04, P14.01, P14.05 and P15.02 remain prerequisites. Retain P25.25, Book 1 GO and P26.01 holds.

From this directory with Bash, JDK 21 and LIB pointing to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars, compile the engine and phone separately.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.04/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/phone" ui/phone/src
java -cp "$out/phone:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.ui.phone.CallLayerTest
```

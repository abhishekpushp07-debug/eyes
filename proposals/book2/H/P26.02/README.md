# P26.02 · Checkout-local producer switch

Enrol a complete task inventory before the first input read. The trusted verifier calls
drained once per actual task after checking fresh results and draining its events.
On build failure or missing events call cancel. Route every checkout change through
edit and call close on supervisor shutdown. Keep local effects bounded and synchronous.
Do not wait on another process while holding the owner.

The last successful callback selects the invocation inside the same lock as retirement.
Consumption rechecks selection and retires it before applying one local effect.
This JVM component does not authenticate the verifier or detect an unreported edit.
Gradle wiring, process loss, persistent publication and the two-book build remain open.

## Reproduce with existing compiler and JUnit jars

```bash
set -eu
src=proposals/book2/H/P26.02/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore ProducerSwitchTest
```

# P26.02 · Checkout-local producer switch

Enrol the task instances and exact leaf case IDs before the first input read. Call
`beforeRead` once per task and abort on rejection. Forward each leaf result once.
A failed, unexpected or duplicate case retires the entire build. The trusted verifier calls
drained once per actual task with every parsed report leaf after draining its events.
Use the same exact class and parameter identity for inventory, callbacks and reports.
Pass false for every non-pass, including skips. Never collapse duplicate leaves.
The caller must read fresh reports belonging to that task and cancel on parse failure.
On build failure or missing events call cancel. Route every checkout change through
edit and call close on supervisor shutdown. Keep local effects bounded and synchronous.
Do not wait on another process while holding the owner.

The last successful callback selects the invocation inside the same lock as retirement.
Consumption rechecks selection and retires it before applying one local effect.
This JVM component does not authenticate the verifier or detect an unreported edit.
Gradle wiring, process loss, persistent publication and the two-book build remain open.

Supply the local parser to `consume`. Under the checkout lock it reads the books
and rows once, validates eligibility and passes a detached row list to the effect.
The in-memory union checks prerequisites and proof names only. The gate must still
verify module reports and a reviewer must inspect evidence. See `docs/gate.md`.

## Reproduce with existing compiler and JUnit jars

```bash
set -eu
src=proposals/book2/H/P26.02/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore ProducerSwitchTest LedgerEligibilityTest GradleReportsTest
```

For default Gradle JUnit XML use reportId(className, name) for both the inventory
and the callback. After closing all writers call drainXml with the registered task,
path, outcome and every fresh suite file from its exclusive output directory.
The verifier must supply the complete file list and bounded task-owned reports.
Names must match XML after entity decoding. Unknown case elements, retries,
skips, malformed reports and inconsistent totals retire the invocation.
This does not establish output freshness or connect the Gradle listeners.

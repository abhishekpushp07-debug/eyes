# P39.02 · Episode eligibility

Partial JVM proposal. The engine owns the handover. `Handover` and `NoNextReason` are stand-ins for P35.07. Replace them with the approved engine types before integration. The caller supplies the trusted selection and any adjusted deadline. Reading the policy never issues a grant, writes a gate, or posts a notification. An independent occurrence record remains necessary for one-time effects after a rollback.

The public policy can be used across modules. Five existing tests cover pace, clock boundaries, terminal reasons, cleared gates and repeatability. Two new tests cover one clock sample per decision at the limits of Long and a cleared wait with a terminal handover. All inputs are synthetic. P39.01, P35.07 and P26.04 remain dependencies. The Book 1 GO, P25.25, P26.01 and P35.25 GO holds remain.

Run from this directory with Bash, JDK 21 and `LIB` set to the existing pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" services/core/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.services.core.AccessPolicyTest
```

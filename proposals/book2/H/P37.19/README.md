# Object nomination review

P37.19 is an isolated JVM draft. Review one pin at a time against three independent sets for the same title revision. Supply verified single-thing citations, writer clearance covering every side and handling, and explicit owner model approvals. A nominee alone creates no binding. An attempted block without an exact approval must fail with `BIND_MODEL_NOT_APPROVED`. A null hold only clears this preflight.

Supply incremental packaged bytes per state, counting shared bytes once. Zero additional bytes may describe shared data. Missing, negative, overflowing and all-zero totals leave cost unknown. The draft interprets 700 KB conservatively as 700,000 bytes. For each explicit state supply distinct, validated still IDs and their pickable regions, required regions after applying `onlyIn`, and the raking still ID for held light. Keep level zero and playable 2D available independently.

Pass the reviewed nominees from one source file to `nominationReport`. It returns Markdown in case-sensitive ID order with LF endings. The draft accepts ASCII letters followed by letters, digits, underscores or hyphens and rejects repeated IDs. This conservative report grammar awaits the real parser. Missing estimates stay visibly pending. The report never grants clearance.

Eight synthetic tests cover approval isolation, cost boundaries, per-state fallback, exact Markdown and malformed records. The 35-pin audit, citation check, generation from the real nominee file with verified estimates, approvals reader, actual compiler checks with zero and unauthorized blocks, and full P37.03 validation remain open. Preserve CAST-01, P25.25, owner GO, approved P26.01 and P35.25 GO. No title or asset changes.

## Reproduce

Run from the proposal root with Bash, JDK 21 and LIB pointing to existing Kotlin 2.5.0 and JUnit jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$out" proposals/book2/H/P37.19/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.check.ObjectNominationTest
```

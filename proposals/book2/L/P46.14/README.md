# P46.14 · Crash records without stories

Synthetic JVM proposal for :platform. From the directory containing the L pockets
with JDK 21 and JARS pointing to the existing Kotlin 2.5.0 and JUnit jars, run

```bash
set -e
build=$(mktemp -d)
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$cp" P46.13/platform/src/main P46.14/platform/src -d "$build/scrub.jar"
java -cp "$build/scrub.jar:$cp" org.junit.runner.JUnitCore studio.platform.CrashScrubTest
```

Supply only an already matched guard exception class and Java stack for a crash.
Otherwise use P46.13's normalized frames. Retain up to 32 qualified studio methods
in order. Other, malformed and excess frames contribute only to the count. Keep
paths, logs, messages, saves and record timing outside the report. The sender owns
the envelope, consent, admission and deletion references.

The model, tier, title, numeric version and build conventions, episode bounds,
studio package prefix and class grammar are provisional. P46.09 accepts only its
narrow synthetic crash example. Verify approved registries, guard pairing, trusted
class sources, obfuscation and retracing, platform and service boundaries and
privacy checks before integration. P13.15 and P46.13 remain open. No sending.

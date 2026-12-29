# P46.14 · Crash records without stories

Synthetic JVM proposal for :platform. From the archive root on JDK 21 with JARS
pointing to the existing Kotlin 2.5.0 and JUnit jars, run

```bash
set -eu
out="${OUT:-$PWD/build/l3}"
mkdir -p "$out"
p=proposals/book2/L
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx256m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:-UsePerfData -Djava.io.tmpdir="$out")
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$cp" "$p"/P46.13/platform/src/main "$p"/P46.14/platform/src -d "$out/scrub.jar"
java "${vm[@]}" -cp "$out/scrub.jar:$cp" org.junit.runner.JUnitCore studio.platform.CrashScrubTest
```

Supply only an already matched guard exception class and Java stack for a crash.
Otherwise use P46.13's normalized frames. Retain up to 32 qualified studio methods
in order. Other, malformed and excess frames contribute only to the count. Keep
paths, logs, messages, saves and record timing outside the report. The sender owns
the envelope, consent, admission and deletion references.

CrashReport.scrub is pure. It cannot tell that a local ExitRecord selected at
millisecond 11 under a cutoff of 10 has survived a deletion at 20 or a same-day
regrant. To reproduce, retain that record and scrub it after either change.
The local scrub still succeeds. Never use a bare record or report for delayed work.

On one writer call PendingCrash.capture once per matched incident with its original
context, trusted timestamps, one history entry or null for unsupported history,
and live, non-reentrant P46.13 window and Diagnostics grant lookups. Empty or
ambiguous history fails closed. A history crash may use an already paired guard
only if both times match exactly. Matching times alone cannot prove pairing.
The pending value keeps the scrubbed result and local checks outside the report.
Retire the window before deletion, withdrawal or replacement, keep it null while
blocked and never reinstall retired objects. Drop pending work on retirement.
If a callback arrives late, take() checks both identities and consumes its one
chance even on refusal. Use the result immediately on that writer. It conveys
no upload permission. Never replay history as a fresh P46.15 incident.

Seven new JVM cases exercise one-shot delivery, equal-day regrant, deletion
with the same grant, mismatched guard time, withdrawal, retirement while scrubbing
and ambiguous inputs. Four existing cases check the closed report and scrub.

The model, tier, title, numeric version and build conventions, episode bounds,
studio package prefix and class grammar are provisional. P46.09 accepts only its
narrow synthetic crash example. Verify approved registries, guard pairing, trusted
class sources, obfuscation and retracing, platform and service boundaries and
privacy checks before integration. P13.15 and P46.13 remain open. No sending.

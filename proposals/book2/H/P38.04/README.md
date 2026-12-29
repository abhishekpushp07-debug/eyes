# Compiler audio limits

Call AudioChecks.check before accepting an audio entry for packaging. Supply the same
immutable file measurements and sidecar snapshot as the provenance pass. Stop on
any diagnostic. Feed all note tags for that entry in minutes and two second digits.
Use an empty list only when no voice note references the asset.

Targets are per use. Set a byte cap, an exclusive true peak ceiling in dBTP and
a LUFS target for every use except peak-only cues. Voice also applies a conservative
48 kbps average including container overhead. Loudness allows half a LU either way.
Pass AudioChecks.intakeTargets() for the P38.02 draft. For title replacement cues,
the decoded duration must be at most 400 ms and peak within 0.25 dB of −6 dBTP.
Keep existing custom ceiling-only policies separate. Built-in effects need their
own size policy. Codec inspection, intake tempo and compiler registration remain open.

AudioTargetsParityTest compares every bus with the checked-in draft targets.toml.
Override its location with -Daudio.targets=/path/to/targets.toml on the JUnit JVM.
To check drift, point it at a temporary copy with the bed target changed to −28.
Expect the comparison to fail. The test handles only the current integer bus tables.

From checkout root with existing Kotlin and JUnit jars in LIB
```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" proposals/book2/H/P38.0{3,4}/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.{AudioChecks,AudioTargetsParity}Test
```

For a staged manifest use AudioChecks.checkStaged with a frozen staging directory,
independent measurements, digest-bound declarations and all script tags grouped by id.
It reads each sidecar once. Only consume a non-null packAssets result. The local CSV
is diagnostic even on failure. Keep staging frozen until packing finishes.
Run the command above with AudioChecksTest to reproduce a missing permission and a
second mismatched tag in one batch, then correct both to admit both hashes.

On JDK 17+, the staged check streams each otherwise eligible <id>/<id>.ogg
and verifies its byte count and SHA-256 before exposing the batch. A missing,
linked or changed file blocks the projection even if its original sidecar remains.
The batch test replaces three bytes with three different bytes, then removes the
take and links a different take with matching bytes. All three must block packing.

# P38.12 · Sound inventory draft

From checkout root with JDK 21 and existing Kotlin 2.5 and JUnit 4 jars in LIB, run

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/P37.02/checks/AssetId.kt" "$p"/P38.{03,04,07,12}/src "$p/P38.12/checks"
java -cp "$out:$cp" org.junit.runner.JUnitCore \
  studio.script.compiler.{AudioProvenance,AudioChecks,HeardAlone,SoundUse}Test \
  studio.script.cli.SoundStatusTest
```

Call SoundUse.collect once per language with the complete episode map, including silent
episodes. Supply one binding per occurrence, using a stable site label and asset ID.
For P29.18 app, contact and stranger mappings, TONE with the exact ID `none` means
intentional silence and creates no asset row. An episode with only silent mappings
still has its summary. Keep distinct bindings of a shared cue, even across episodes.
Do not feed playback retries or rewind events into this static report.
Pass title files and studio defaults separately with measured assets, frozen P38.03
sidecars including declarations, writer decisions and P38.04 limits. A title file
takes precedence even if invalid. Tones, ringtones and stream effects use cue assets.
Use BED or VOICE for a bed or spoken line on a stream. Only cue and bed assets may
fall back to verified defaults. Voice notes need a duration tag. Pass the current
take digest only for a binding whose full set of marks passed P38.06.

Call SoundStatus.run with sound status [--release], the complete result and a local
report writer. Keep this report out of packs. Counts are distinct IDs per episode
except for default beds and cues, which count every use. Present means a matching
file exists. Failed provenance includes invalid or missing evidence. A missing file
is reported separately. Every problem includes the binding location and a fix.
Stop on invalid inventory, a failed output write or a nonzero release result.

Only synthetic bindings and limits are tested. The harness compiles the CLI and
compiler together with a stand-in AssetId. Actual title and owed-list comparisons,
binding extraction, mark validation wiring, CLI registration and parity with the
complete release compiler including unused manifest assets remain open. Retain all
integration and chapter holds.

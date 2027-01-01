# Voice size scenarios

Call `sizeVoice` with `size --voice`, the resolved seasons and a local print
stream. Return 0 for a complete comparison including over-budget options, 1 for
invalid inventory, arithmetic overflow or output failure, and 2 for bad usage.
Discard incomplete output on failure. Keep the report out of packs.

For each season, give `VoiceWeight.Season` the P36.16 budget and the same
episode numbers, including an empty list for every silent episode. Supply all
distinct spoken material across branches, including unvoiced lines. Count
shared lines once per episode. Exclude messages, cues, effects and beds from
the speech list. Supply stable casting IDs and no text.

* For a whole voice note, pass its written m.ss tag and transcript line count.
* For each recording, call, scene or stream line, pass the resolved P27.04
  profile duration in positive integer milliseconds. Leave the note tag null.
  A missing duration fails the comparison.

The first table attributes each kind's time to script or profile. The second
compares notes, everything and nothing. The last groups casting totals by
speaker and level. The basis column describes the level's calculation.
Everything is always an estimate using profile times plus written notes, even
when a particular speaker contributes only one kind. Notes lists just speakers
with notes. Missing speakers at this level contribute zero lines and seconds.

The draft assumes 24, 32 and 40 decimal kbps. Supply three distinct positive
rates to compare other choices. Payload bytes round up once per episode.
Container overhead is excluded. Compare against 12 MB per episode and 8 MB
times the episode count for the season. The season row sums rounded episode
sizes. These are planning figures. Keep the measured file and release checks.

## When a voice path also supplies a bed

The compatibility call `VoiceWeight.report(season)` and the existing
`sizeVoice` handler assume every measured voice path is speech only. They
can underestimate a bed stored at a voice path. Before routing the command,
provide two independently resolved inputs to
`VoiceWeight.report(season, retainedAudio, expected)`.

* Resolve `retainedAudio` from checked packs. For each episode include all
  explicit non-speech audio paths as measured assets. P36.16
  `pack.ambientUses(manifest)` covers explicit ambient stages only.
* Resolve `expected` independently from source. Each `EpisodeMedia` holds
  every measured path for that episode in `uses` and the explicit non-speech
  audio subset in `retainedAudio`. Include all episodes in both maps,
  supplying empty sets where appropriate.

The overload returns null for mismatched episode keys, measured assets or
selected roles, and for selections outside the measured audio inventory.
Never fall back to the compatibility call after a mismatch. The projection
keeps nonvoice assets and selected voice paths before charging each digest
once per episode. The same path can be speech only in another episode.

The caller must verify the title, edition, season, pack integrity and source
bindings before calling. The comparison cannot detect a shared omission if
both input maps come from the same incomplete inventory. Keep unknown roles
unresolved. Never substitute empty sets for missing evidence.

## Reproduce the isolated checks

From the proposal checkout root set LIB to the existing Kotlin 2.5.0 compiler
and runtime jars with JUnit 4.13.2 and Hamcrest 1.3. Use JDK 21.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile() {
    java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
      org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -classpath "$cp" -d "$out/report.jar" \
  "$p/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt" \
  "$p/P38.15/src/main/kotlin/studio/script/compiler/report/VoiceWeight.kt"
src="$p/P38.15/src"
compile -classpath "$cp:$out/report.jar" -d "$out/tests.jar" "$src/main/kotlin/studio/script/cli" "$src/test"
java -cp "$out/tests.jar:$out/report.jar:$cp" org.junit.runner.JUnitCore studio.script.cli.SizeVoiceTest
```

Only synthetic tags, speakers, durations and file measurements are tested.
The 240-second example verifies arithmetic. Actual title checks, binding and
profile extraction, casting-sheet integration, CLI registration and Gradle
checks remain open. Retain the integration and chapter holds.

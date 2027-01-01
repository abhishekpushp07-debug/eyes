# Voice size scenarios

Call `sizeVoice(args, packs, sources, output)` after selecting a title.
Pass `size --voice`, the two season maps below and a local print stream.
Return 0 for a complete comparison including over-budget options, 1 for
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

Supply one entry per requested season in both maps. The integer map key is
the positive display ordinal, distinct from the season ID. For each entry
provide a `VoiceBinding` from that side of the comparison.

* Use the exact title ID, manifest version (`edition`), season ID and
  display ordinal. Use one title and version across the command. Keep the
  season IDs distinct.
* Include every episode number and its lowercase SHA-256 content hash.
  Use the checked pack header's `contentHash` and the corresponding expected
  values from the current build. These are canonical episode hashes,
  distinct from file measurements and the structure hash.
* For `VoicePack`, supply the season comparison and the explicitly retained
  audio paths per episode, resolved from checked packs. P36.16
  `pack.ambientUses(manifest)` covers explicit ambient stages only.
* For `VoiceSource`, resolve each `EpisodeMedia` independently from the
  selected source. Include all measured paths in `uses` and the non-speech
  audio subset in `retainedAudio`. Include every alias before digest
  deduplication. Provide explicit empty sets for known empty episodes.

The handler compares bindings and passes both inventories to the strict
report. Any mismatch or invalid season returns 1 before printing any
comparison. An output failure can still leave partial output. The
three-argument handler rejects any measured voice path without evidence.
The one-argument `VoiceWeight.report` retains its speech-only assumption.

The caller must check pack integrity, episode and asset references, source
bindings, the selected title and complete season membership first. Do not
copy evidence between the two maps or infer empty roles. Agreement cannot
detect a shared omission or authenticate caller-supplied values. The
producer and dispatcher registration remain open.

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
k=kernel/src/main/kotlin/studio/kernel
compile -classpath "$cp:$out/report.jar" -d "$out/tests.jar" "$src/main/kotlin/studio/script/cli" "$src/test" \
  "$k"/{Ids,Outcome,Problem,SourceRef}.kt
java -cp "$out/tests.jar:$out/report.jar:$cp" org.junit.runner.JUnitCore studio.script.cli.SizeVoiceTest
```

Only synthetic tags, speakers, durations and file measurements are tested.
The 240-second example verifies arithmetic. Actual title checks, binding and
profile extraction, casting-sheet integration, CLI registration and Gradle
checks remain open. Retain the integration and chapter holds.

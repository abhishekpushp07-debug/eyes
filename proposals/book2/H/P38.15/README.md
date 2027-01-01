# Voice size scenarios

The isolated handler accepts `size --voice` and a local print stream.
Return 0 for a complete comparison including over-budget options, 1 for
invalid inventory, arithmetic overflow or output failure, and 2 for bad usage.
Discard incomplete output on failure. Keep the report out of packs.

## Check an emitted development title

Call `sizeVoice(args, selected, files, output)`. Pass the `TitleSource` from
`ManifestReader.read` and all the emitted `.pack` files as byte arrays. Use
title-relative keys including `title.pack` and e.g. `s1/e01.pack`. Keep the
source directory stable for the check. Pass no index or asset files.

`VoiceWeight.checkedReports` reads the selected manifest and cast again,
prepares the current compilation and checks all pack paths and exact bytes.
`PackReader` checks title and episode identities. The manifest sets season
order and episode membership, including episodes with no speech or media.
The bound source supplies note lengths, declared speaker IDs, measured art
bindings and selected stage beds. The emitted instructions, asset references
and P36.16 ambient selection supply the comparison. A path used for a note
and a bed stays in every scenario, once per episode that needs the bed.

Use this entry only for chat messages, paired single voice notes and explicit
ambient beds. A written note with a paired transcript counts as one line,
even before a take exists. A note from a speaker outside the declared chat
membership fails the comparison before any season prints. The compiler
exempts the player and chats with no listed members. A membership warning
on ordinary text alone does not affect the quote.

The compiler pairs a quoted transcript only when the written speaker
and time match. It can skip intervening author notes. A different sender
on the quoted line leaves the voice unpaired, even if both tokens resolve
to one person. For a rejected title, the handler reports one title-level
error. The whole-title comparison cannot identify a failing season.
Use the compiler diagnostics for individual source locations. The two
map-based handlers still name a season when its own comparison fails.

Bind a measured take explicitly with `[[art]]`.
Use the compiler's `assets/audio/voice/e1/name.ogg` layout. Supported titles
have only voice-kind measured files, no other media uses and no sound table
overrides beyond beds. Unsupported stage cues, tension, non-chat speech
and incomplete inventories fail the comparison. The same applies to a
cover, banner, wallpaper, lock wallpaper, contact avatar, app icon or
custom status indicator. The compiler can match those references to a
voice file by ID. A match cannot establish the visual cost. The built-in
microphone indicator needs no title file and remains supported.

The argument check does not verify an output directory, its index,
moved media bytes or playback.

## Compare already resolved scenarios

The earlier `sizeVoice(args, packs, sources, output)` is a comparison for
prechecked inventories. It cannot establish the selected title or detect
the same omission in both maps. Keep it separate from command routing.

For each season, give `VoiceWeight.Season` the P36.16 budget and the same
episode numbers, including an empty list for every silent episode. Supply all
distinct spoken material across branches, including unvoiced lines. Count
shared lines once per episode. Exclude messages, cues, effects and beds from
the speech list. Supply stable casting IDs and no text.

* For a whole voice note, pass its written m.ss tag and transcript line count.
* For each recording, call, scene or stream line, pass the resolved P27.04
  profile duration directly as `profileMs = profile.durationMs(text)`. Supply
  positive `Long` milliseconds and leave the note tag null. Missing, zero or
  negative durations and arithmetic overflow reject the whole comparison.
  Recompile callers of the earlier draft. For stored `Int` or `Int?` values,
  use `ms.toLong()` or `ms?.toLong()` in construction and `copy`. Read
  `profileMs` as `Long?`. Existing integer literals still work.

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
detect a shared omission or authenticate caller-supplied values.

## Run the complete SizeVoiceTest suite

Run from a checkout of `5318a2bce38e7d2a08aaed51390d89613e977155`
with the two H proposal folders available under `proposals/book2/H`.
Use Bash and JDK 21. Set LIB to the existing Kotlin 2.5.0 compiler, runtime
and serialization plugin jars, kotlinx serialization, immutable collections,
coroutines, TOML, JUnit 4.13.2 and Hamcrest 1.3. The report belongs to
`:script:compiler` and uses its internal preparation step. Only the report
compilation needs access to those compiler internals.

```bash
set -eu
p=proposals/book2/H
: "${LIB:?Set LIB to the folder of pinned jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp=${cp%:}
compile() {
    java -Xmx1400m -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
      org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 "$@"
}
compile -classpath "$cp" -Xplugin="$LIB/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar" \
  -d "$out/tech.jar" kernel/src/main script/{model,compiler}/src/main
cp="$out/tech.jar:$cp"
src="$p/P38.15/src"
report=main/kotlin/studio/script/compiler/report
compile -Werror -Xexplicit-api=strict -classpath "$cp" -Xfriend-paths="$out/tech.jar" \
  -d "$out/report.jar" "$p/P36.16/src/$report/"{MediaBudget,AmbientUses}.kt "$src/$report/VoiceWeight.kt"
compile -Werror -classpath "$out/report.jar:$cp" -d "$out/tests.jar" \
  "$src/main/kotlin/studio/script/cli/SizeVoice.kt" "$src/test/kotlin/studio/script/cli/SizeVoiceTest.kt"
java -cp "$out/tests.jar:$out/report.jar:$cp" org.junit.runner.JUnitCore studio.script.cli.SizeVoiceTest
```

Expect 15 passing tests. The profile test uses 4,294,968,094 milliseconds,
which would shrink to 798 milliseconds if narrowed to `Int`. It checks the
time, casting row and byte estimate, then checks that invalid durations and
overflow in a later season produce just one diagnostic and no tables.

For each historical comparison below, start with `VoiceWeight.kt`,
`SizeVoice.kt` and `SizeVoiceTest.kt` from H139 at
`1bf7cdda76a00aa5e0baf59372a2c2b015a06f06`. Replace only the named file
for that comparison. Earlier reports take `Int?` and cannot compile the
new `Long` test.

To reproduce the attribution error, use
`SizeVoice.kt` from H138 at `a6644dc036fdb953a3dab8e369502a4f6f866064`
with the H139 report and tests. The attribution test checks the warnings at
lines 3 and 5 of season 2. An excluded speaker on both lines yields two
membership warnings. Changing only the quoted sender yields a missing
transcript warning on the note and a membership warning on the quote.
H138 incorrectly names season 1 for both rejections. The corrected
handler returns 1 with one title error and no tables. A matching pair
from the listed member still counts as one 72-second line.

To expose the earlier casting error, use `VoiceWeight.kt` from `09468de96afddfde170108616dbae988814c2462`.
The membership test emits a paired 72-second note by a contact
outside a nonempty chat roster. Both note and transcript carry the
compiler's membership warning. The old report still lists this contact
at 72 seconds and returns 0. The corrected report returns 1 with only
one diagnostic. The same test checks a player note, an open roster
and a warning on ordinary text.

The visual test emits three synthetic titles. The built-in microphone
indicator must permit a comparison. Reusing the measured note as the cover
or a contact avatar must fail before printing any tables. To reproduce the
old result, use VoiceWeight.kt from 38c6eea30736f4fa6af9730459a948bc41abd15e
with the same test. Both unsupported inputs then produce a zero-byte OK row
at the no-speech level.

Other tests use synthetic material. The 240-second example verifies arithmetic.
The emitted fixture exercises the actual compiler, two seasons, a silent
episode, a measured shared path and an unrecorded note. Full title coverage,
profile extraction for recordings, calls, scenes and streams, the remaining
media roles, casting-sheet integration, CLI registration and Gradle checks
remain open. Retain the integration and chapter holds.

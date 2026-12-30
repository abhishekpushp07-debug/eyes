# Phase 62 · The sound bench

**Goal.** A voice note the player has already heard three times turns out to hold a second story behind the voice. He turns the
voice down with his own finger and hears where the man really was.

**After this phase** a recording opens on a bench: its sound drawn as a picture, its layers heard apart, its cut found, its
sides told apart, dated by a sound of a known hour, and laid beside a second recording to ask: the same room, or not. A title
without a bench shows nothing of it. A player who hears nothing does the same thing with the same finger and gets the same second.

**Exit gate**
1. On the fixture title a background layer names a place, and a cut is found by a mark at most 500 ms from its true position. [SIM]
2. Three layers and a stereo voice play in step for ten minutes on a weak phone, drift 0 frames. [JVM for the mix, DEV for the ear]
3. Every one of the six instruments is solved from end to end with the sound off, and once more through the screen reader alone. [SIM, SHOT, DEV]
4. The robot plays the fixture on every road: 0 stuck states. [SIM]
5. The strip moves without a dropped frame and without an allocation while it is drawn. [JVM for the allocation, DEV for the frames]

**Reads** `survey/media-render.md`, `CONTRACT.md` sections 2 to 6, `docs/chat-motion.md` for the feel of a drag.

**Stands on** `Body.Media` with a voice asset, `VoicePeaks`, `TitleSound`/`VoiceBus` (one speech slot), `PackAudio`, `PackDataSource`,
`ImageSlot`, `SurfacePlugin`, `ResolveTool`, `VisibleToolOptions`; from the foundation `EpisodePack.tables`, `Target.Moment`, `ToolKinds`
(S02), `TableSpec` and asset kind `bench` (S01), `P62Wiring.kt` and the lexicon file of the phase (S11).

**Gives** `SoundBench`, `SoundLayer`, `SoundMark`, `SoundHour`, `SoundSide`, `LayerKind` in `studio.script.model.story`.
`SoundMark` is also the caption of any other sound with a time in it (radio in Phase 65): `channel = null`, `text` = what is heard.

## Decisions of this phase

- **The bench is a score, and the text is on the fader.** While the voice is up, a sound behind it is only a smudge: a hearing player
  half hears it, a deaf player reads "something behind the voice". Turn the voice down and the whistle is heard, the picture of the
  voice fades with it, and the words stand up out of the smudge, all by the same finger in the same second. That is one road with two
  senses, not a transcript in a menu. The words show whenever the sound of the game or the phone is off, a screen reader is on, or
  the player taps "Aa". Nobody is asked whether he is deaf.
- **Text says what it sounds like, never what it proves.** "Lambi seeti, phir patri par dhak-dhak", not "train". The compiler refuses a
  mark that contains the answer.
- **The recording moves, the cursor stands.** The strip slides under a line in the middle, so the finger never covers what it points
  at, and half a second is 24 dp wide instead of 3.
- **20 ms is the only grain.** One column of the picture, one packet of the file and one frame of an answer are the same 20 ms.
- **One file, always five channels (5.0).** Layers in separate files drift apart. The mix is ours: the bench decodes once and plays from its own tape (ADR-3062),
  each gain moves over 10 ms so that a fader never clicks.
- **The tool does the sum, the player makes the link.** Dating a recording means laying a known hour on a heard sound. The bench then
  writes the time under the whole strip. No arithmetic, no table.
- **Nothing is marked for the player.** The number of sounds, "2 of 3 found" and coloured hints do not exist. The list of options after
  three misses is the only help, as for every other tool.
- **A bench must not lie.** `soundprint.py` measures what the title claims: the layers are really apart, the cut is really in the file, two
  recordings said to be from one room really share its hum. A claim that is not in the sound stops the export.

## The split

Ring: L lead, W1 tools and compiler, W2 engine and media, W3 screen. Checker is the next in the ring, watcher the one after.

---

## P62.01 [U] :script:model: The bench as data

Builder L

Files:
- `script/model/src/main/kotlin/studio/script/model/story/SoundBench.kt`
- `script/model/src/test/kotlin/studio/script/model/story/SoundBenchTest.kt`

The shared types. A mark carries the channel its sound is really in; layer and side follow from it and are never written twice. A bench
belongs to a voice note of the story; its layered file is a second asset. A damaged bench says so and is not offered.

Done when:
- [JVM] SoundBenchTest: layer and side from the channel; ten damaged benches are refused; a bench and an hour survive the pack

## P62.02 [U] :script:model: The table of benches

Builder L. Depends on: P62.01, `EpisodePack.tables` (S02)

Files:
- `script/model/src/main/kotlin/studio/script/model/story/SoundTable.kt`
- `script/model/src/test/kotlin/studio/script/model/story/SoundTableTest.kt`

`tables["sound"]` holds `benches` and `hours`. The reader gives back the benches that are valid and leaves out the rest; a damaged table is
an empty one. An episode without the table costs nothing and its pack does not change by one byte.

Contract:
```kotlin
public class SoundTable(val benches: List<SoundBench>, val hours: List<SoundHour>)
public val TABLE: StoryTable<SoundTable>; public fun SoundTable.Companion.of(pack: EpisodePack): SoundTable
```

Done when:
- [JVM] SoundTableTest: round trip; one damaged bench among three leaves two; a table of the wrong shape is empty and nothing is thrown; a pack without a table keeps its bytes

## P62.03 [U] :engine: What an ear would catch

Builder W2. Depends on: P62.01

Files:
- `engine/src/main/kotlin/studio/engine/bench/Hearing.kt`
- `engine/src/test/kotlin/studio/engine/bench/HearingTest.kt`

A pure rule for the written road, tuned to what the sound itself does (gain is the cube of a level, so half a level is 18 dB). A `Mix` holds a level
from 0 to 100 for each layer and the turn of the head from -100 (left) to 100 (right). For a mark and a mix the rule says `CLEAR`, `SMUDGE` or
`SILENT`. Its own layer below 20 is silent. Only the voice hides, and only while it is more than half as high as the sound behind it: then a mark in
ROOM or BEHIND is a smudge, otherwise clear. With the head turned past 50 the voice of the other side is a smudge, past 80 silent. A mark for the whole recording is always clear. In a pause of the voice
the sound behind is clear without any fader: an attentive player may notice it alone, and both roads get that gift.

Contract:
```kotlin
public enum class Clarity { CLEAR, SMUDGE, SILENT }
public fun SoundBench.clarity(mark: SoundMark, mix: Mix): Clarity
```

Done when:
- [JVM] HearingTest: the table of 24 cases above with both edges of every limit; the rule never gives a hint: a smudge carries no text

## P62.04 [S] tools: Recordings made out of nothing

Builder W1

Files:
- `tools/assets/soundscape.py`
- `tools/assets/test_soundscape.py`
- `titles/_fixtures/p62/sound/*.toml`

A small synthesiser for tests: a score in TOML makes layers as WAV. A babble with the rhythm and the resonances of speech and no words in any
language; a room with its own mains hum, harmonics and noise; behind it a two-tone horn with wheels, a bell, a pressure whistle. A cut takes a
piece out of every layer, so the hum jumps in phase exactly there. Same score, same bytes. No recording, no voice of a person, no download.

Done when:
- [TOOL] `tools/assets/test_soundscape.py`: same score twice gives the same bytes; the hum breaks at the cut within 20 ms and nowhere else; each layer is silent where the score is silent

## P62.05 [U] tools: Soundprint, one command from layers to bench

Builder W1. Depends on: P62.04

Files:
- `tools/assets/soundprint.py`
- `tools/assets/test_soundprint.py`

`soundprint.py voice.wav room.wav behind.wav --out <name>` writes `<name>.ogg`, one picture a layer and `<name>.bench.json` with what a machine can know:
length, channels, picture names, sums. The file is always 5.0 (Android's rules seem to ask every phone for it; a phone has to show it): voice 0 and 1, room 2, behind 3 and 4. A picture is an alpha
mask, wave above and pitch below, one column for 20 ms, 40 Hz to 8 kHz on a scale that follows the ear, folded into rows of 2000 columns so that no
weak phone gets a wide texture. The tool measures and refuses: the voice leaks into another layer above -40 dB; a length that differs between layers;
`--cut 12.40` when no break of the hum lies within 40 ms; `--same-room other.ogg` when the hums differ.

Done when:
- [TOOL] `tools/assets/test_soundprint.py`: the four refusals each on a sound made to earn it; the picture of a 1 kHz tone has its line in the right row within 2 rows and its first column within one column; ten minutes export under 60 s, picture under 300 KB

## P62.06 [U] :script:compiler: The layered file is checked, not trusted

Builder W1. Depends on: asset kind `bench` (S01)

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/BenchSidecar.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BenchSidecarTest.kt`

Reads the Ogg header and the sidecar. Opus with the five channels of 5.0, at most 96 kbps and ten minutes, sum equal to the sidecar's, one picture for each layer
with exactly the columns of its length. A wrong file is a diagnostic that names the file and the remedy: run the tool again.

Done when:
- [JVM] BenchSidecarTest: the good file; a mono file, too many channels, too long, a stale sum, a missing picture and a picture that is one row short each give their own message

## P62.07 [U] :script:compiler: Binding a bench, and what would be unfair

Builder W1. Depends on: P62.02, P62.06, `TableSpec` (S01)

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SoundBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SoundBindingTest.kt`, `SoundPackTest.kt`
- `docs/bindings.md` (own section)

`[[bench]]` with `[[bench.mark]]` and `[[hour]]`; `tool = "bench"` with `form = "moment" | "side" | "clock" | "rooms"`. Refused as unfair: a note that no message of the
episode carries; a mark outside the recording; a mark whose text contains the label of an option of its question; a moment with a tolerance under
500 ms; an answer that no mark describes, because then the deaf player has no road; a break the tool measured (`breaks` in the sidecar)
that no mark puts into words, for the same reason; an hour whose source is not shown before the question; a
clock question whose hour and mark do not lead to the declared time; a sound behind the voice of which no word can ever become clear.

Done when:
- [JVM] SoundBindingTest: the four forms bind; each of the nine refusals has its own fixture and its own words
- [JVM] BenchSidecarTest: layers that no `[[bench]]` opens are named with their size (G33); a question about rooms needs both rooms in words
- [JVM] SoundPackTest: a title without a bench compiles to the bytes it had; a better word for a sound restarts no saved game (decision 60)

## P62.08 [S] titles: The fixture title of the phase

Builder W1. Depends on: P62.04, P62.07

Files:
- `titles/_fixtures/p62/**`

One short episode, two characters, five questions, one for each form and one for the cut, plus one question in which the bench is not bound (level 0).
Dull names, no word of any real title. Everything that sounds comes from P62.04.

Done when:
- [SIM] `sim/src/test/kotlin/studio/sim/BenchTitleTest.kt`: the title compiles with no finding but the one that decision 96 wants for its unbound question, and once more without its bindings (level 0) and plays to its end both times

## P62.09 [U] :engine: What is open to be taken apart

Builder W2. Depends on: P62.02

Files:
- `engine/src/main/kotlin/studio/engine/bench/RevealedSound.kt`
- `engine/src/test/kotlin/studio/engine/bench/RevealedSoundTest.kt`

From a `SessionState`: the benches whose voice note has been shown, in the order in which they came, and the hours whose source has been shown. Nothing else
leaves the engine: not how many are to come, not which mark answers, not the option.

Done when:
- [JVM] RevealedSoundTest: a note behind a branch not taken never appears; an hour appears at the very step its paper is shown; a restored session gives the same list

## P62.10 [U] :engine: Answers in sound

Builder W2. Depends on: P62.09, `Target.Moment`, `ToolKinds` (S02)

Files:
- `engine/src/main/kotlin/studio/engine/bench/BenchAnswer.kt`
- `engine/src/test/kotlin/studio/engine/bench/BenchAnswerTest.kt`

The four answers as existing targets: a moment of this note (`Moment`), a side (`Hotspot(note, "left" | "right")`), a clock time (`Time`), another recording
(`File(note)`). An answer about something that has not been shown is refused before it is counted as a miss. The list of options opens after three misses and
each of its rows submits the target its option declares; for that the bench has its row in `VisibleToolOptions.visibleInput`.

Done when:
- [JVM] BenchAnswerTest: a mark 500 ms off is right, 520 ms off is a miss; a note not yet shown cannot be named; the list submits its declared answer in every form
- [SIM] the robot plays P62.08 by its answers and by its lists: 0 stuck states

## P62.11 [U] :media: The mix

Builder W2. Depends on: P62.01

Files:
- `media/src/main/kotlin/studio/media/bench/LayerMix.kt`
- `media/src/test/kotlin/studio/media/bench/LayerMixTest.kt`

Plain arithmetic on 16-bit frames: 2 to 4 channels in, stereo out. Every gain moves in a straight line over 10 ms. Turning the head makes the near side
full and the far side quieter and duller, so that one loudspeaker still tells left from right by level. Nothing is delayed (the first order wanted half a
millisecond): on one loudspeaker both ears add up, and a late copy would cut a hole into the voice. Sum limited softly, never wrapped. One channel's frame n
always leaves as frame n.

Done when:
- [JVM] LayerMixTest: a fader from 100 to 0 in one call makes no step larger than the ramp allows; a layer at 0 adds exactly 0; ten minutes of clicks in three layers leave in the same frame; full level in all channels does not wrap; 1 s is mixed in under 5 ms without allocating

## P62.12 [U] :media: The bench player and its fake

Builder W2. Depends on: P62.11

Files:
- `media/src/main/kotlin/studio/media/bench/BenchPlayer.kt`
- `media/src/main/kotlin/studio/media/bench/BenchTransport.kt`
- `media/src/test/kotlin/studio/media/bench/BenchPlayerTest.kt`

Play, pause, seek, half speed, and go round in a span: the ear needs a short piece again and again to find a cut. While the strip is dragged it plays the
40 ms under the line, so a finger can listen its way along. Takes the one speech slot through `TitleSound` and gives it back; pauses on lock, on a call and on
unplugged headphones. A file that will not open ends in `Failed`, and the bench goes on in pictures and words.

Done when:
- [JVM] BenchPlayerTest on the fake: every pair of commands in both orders; a loop never leaves its span; the slot is free after close, after failure and after leaving in the middle

## P62.13 [U] :media: The real transport

Builder W2. Depends on: P62.12

Files:
- `media/src/main/kotlin/studio/media/bench/BenchTrack.kt` and its decoder
- `docs/decisions/ADR-3062-sound-bench.md`

MediaCodec decodes the file once into an unlinked cache file, `LayerMix` turns it into two channels, one AudioTrack with a buffer of 80 to 120 ms plays it, so
that ear and finger stay together. No new dependency. Playing starts while the rest decodes. A phone whose decoder cannot, or without space, falls to the
plain note and the written road.

Done when:
- [BUILD] compiles in `:media`
- [DEV] ten minutes on the weakest phone: 0 frames apart; finger to ear at most 120 ms; no click while a fader is swept

## P62.14 [U] :surfaces: The strip

Builder W3. Depends on: P62.05

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/Strip.kt`
- `surfaces/src/main/kotlin/studio/surfaces/bench/StripMath.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/StripTest.kt`

The pictures of the layers over each other, sliding under a line that stands in the middle; 48 dp a second. A small map of the whole recording below, for long
ways. Drag, fling, stop by touch. The first and the last instant can stand under the line. Only the visible pieces of a folded picture are drawn, from numbers
prepared before; nothing is allocated in the draw block.

Done when:
- [JVM] StripTest: line to time and back is exact at 0, the end and 200 places between, at three densities; a piece on the fold of two rows is drawn once
- [SHOT] 360 dp and tall, dark and light

## P62.15 [U] :surfaces: The faders

Builder W3. Depends on: P62.14, P62.03

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/Faders.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/FadersTest.kt`

One wide fader for each layer that exists, at least 48 dp high, thumb-reach at the bottom. Picture and fader follow the finger in the same frame, the sound within
120 ms. At zero the layer's picture is gone and the phone gives one light tick. A double tap mutes or brings back.

Done when:
- [JVM] FadersTest: three fast moves end on the last one; the screen reader moves in steps of ten and says layer and level; double tap returns to the former level
- [SHOT] voice up, voice down

## P62.16 [U] :surfaces: The written sound

Builder W3. Depends on: P62.03, P62.15

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/WrittenSound.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/WrittenSoundTest.kt`

What sounds under the line, in words, on the height of its layer and on its side. A smudge is drawn as a soft bar with the one sentence "something behind the voice",
the same for every sound. When the rule says clear, the words stand up in place in 180 ms; with reduced motion at once. On when the sound is off, the media volume is
zero, a screen reader is on, or by "Aa". The words are also on from the first second when the phone's own captions are on or the player has read a voice note
instead of playing it; "Aa" stands beside the strip in full size from the first bench, and its choice is kept for every later day and every title (PLAYER.md 7).

Done when:
- [JVM] WrittenSoundTest: the six reasons to show words; a smudge gives neither its words nor their length away, not to the eye and not to the screen reader
- [SHOT] smudge, clear, two sides, font 1.5

## P62.17 [U] :surfaces: Finding the cut

Builder W3. Depends on: P62.12, P62.14, P62.10

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/MarkBar.kt`
- `surfaces/src/main/kotlin/studio/surfaces/bench/BenchPlugin.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/MarkTest.kt`

"Mark here" sets a pin on the line; two small keys move it by 0.1 s; "round and round" plays one second on each side of it. A second press gives the answer. A miss
keeps the place, the faders and the pin.

Done when:
- [JVM] MarkTest: pin, nudge, answer; a wrong mark leaves everything as it stood; without a sound the cut can be found by the broken line of the hum and by its words
- [SHOT] pin set, after a miss

## P62.18 [U] :surfaces: Left and right

Builder W3. Depends on: P62.17

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/Turn.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/TurnTest.kt`

A head seen from above that the finger turns. The voice of that side comes near, the other goes away, in the ear, in the picture and in the words. "From this side"
answers. Only on a bench whose voice has two channels. Works on one loudspeaker, because it changes level and not only place.

Done when:
- [JVM] TurnTest: turned less than half no answer is offered; left stays left in a language written from the right; steps for the screen reader
- [SHOT] turned left, straight, turned right

## P62.19 [U] :engine :surfaces: The clock in the sound

Builder L. Depends on: P62.09, P62.17

Files:
- `script/model/src/main/kotlin/studio/script/model/story/SoundClock.kt` (the compiler proves with it that a question can be solved)
- `engine/src/test/kotlin/studio/engine/bench/SoundClockTest.kt`
- `surfaces/src/main/kotlin/studio/surfaces/bench/HourRail.kt`

The hours the player already knows hang below the strip as small slips with their own words. He drags one onto the line; the whole strip gets its times and the
beginning is written at its start. Any slip can be laid on any sound: the tool never says that it fits. The answer is the beginning, and the key says it in
words before he presses: "Shuru hui: 4:09 pm". The time under the line would be a trap, because after laying the slip the line still stands on the gong.

Done when:
- [JVM] SoundClockTest: over midnight both ways; the minute is the one in which the beginning lies; a slip on the wrong sound gives a wrong time and no warning
- [JVM] SoundClockTest: the answer of the bench is the true minute, so a recorder that runs fast is put right once, on the line (G48)
- [SHOT] slips, slip laid

## P62.20 [U] :engine :surfaces: Two rooms

Builder L. Depends on: P62.15

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/TwoRooms.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/TwoRoomsTest.kt`

A second recording that has been shown slides in under the first, both reduced to their room. The two hums touch at the line: in the same room the lines run on
through the seam, in another they break. "Hear one, then the other" changes every two seconds at the same level. The written road puts the two rooms' words side by side.

Done when:
- [JVM] TwoRoomsTest: only shown recordings; a recording is never compared with itself; the change keeps the level; the answer names the other recording
- [SHOT] same, different, font 1.5

## P62.21 [U] :surfaces: Found by feel

Builder W3. Depends on: P62.17

Files:
- `surfaces/src/main/kotlin/studio/surfaces/bench/BenchDoor.kt`
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/BenchDoorTest.kt`

A voice note that has a bench has one small handle on its wave: pull it down and the note opens in its layers, at the place where it was playing, long before anybody asks a
question. Notes without a bench look as today. Leaving and coming back finds the faders and the place as they stood. The coach shows the pull once, on the first
such note.

Done when:
- [JVM] BenchDoorTest: with and without a bench; the place goes over and comes back; the coach once and never again

## P62.22 [S] :surfaces: Words, reader, large letters

Builder W3. Depends on: P62.16 to P62.21

Files:
- the lexicon file of the phase
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/BenchA11yTest.kt`

All words in Hinglish, Hindi and English. The order of the screen reader is: recording, place, what sounds here, faders, mark. "Next sound" goes to the next thing that can be
heard with the faders as they are.

Done when:
- [JVM] BenchA11yTest: every instrument from open to right answer by reader actions only, in three languages; "next sound" never leads to a smudge's secret
- [SHOT] 360 dp, font 1.5, three languages

## P62.23 [U] Speed and size

Builder W2. Depends on: P62.21

Files:
- `surfaces/src/testDebug/kotlin/studio/surfaces/bench/BenchBudgetTest.kt`
- `docs/book3/phase-62-numbers.md`

Ten minutes, three layers, forty marks. Pictures at most 6 MB decoded at any moment (only the rows of the picture near the line, 11.5 MB would be all), one bench open at a time, everything given back on leaving.

Done when:
- [JVM] first picture under 100 ms after the assets are read; 0 allocations in 200 draws; `clarity` for 40 marks under 0.1 ms
- [DEV] 0 dropped frames while dragging on the weakest phone; open in under 300 ms

## P62.24 [U] The player's walk

Walker: whoever built the least of the screen.

Three walks through P62.08 by the real interface: with sound, with the sound off, with the screen reader and closed eyes. Then a fourth with the bench files taken away.
Each walk writes down every second in which he did not know what to do.

Done when:
- [SIM] `app/src/test/kotlin/studio/app/book3/BenchWalkTest.kt`: the walks reach the end; the notes stand in the report with what was changed because of them

## P62.25 The gate

Files: `docs/book3/phase-62-report.md`

Done when:
- [DOC] the exit gate line by line with its numbers, what waits for a phone, what waits for real recordings made in layers

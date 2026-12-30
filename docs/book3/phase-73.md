# Phase 73 · The end: endings, epilogues, credits, the roads not taken

**Goal.** The end is the one part of a season every player talks about. It has to be his: made by what he did, played in his own phone, and so good that he
wants to know what else could have happened.

**After this phase**
- The season ends in one of its endings. A rule the writer can read decides, and the compiler has proved that every road reaches exactly one.
- The last scene can be anything the phone can be: a paper, a clip, a place, a phone given back. Nothing stands beside it: no "next", no share button, no score.
- Then the names of those who made it. Then the dark phone lights up once more: somebody writes, weeks later. On another road it is somebody else, and one
  person never writes again.
- After that, and only then, his road lies before him: where it turned, what he said there, and that there were other ways. How many, not which.
- From any turn he can live it again. He stands in the second before the question, the same phone in his hand, and his first end stays as it was. What he
  has already lived goes by quickly; the moment something is new, time takes its own pace again.

**Exit gate**
1. The compiler proves for the fixture and for two spoiled copies (a hole, an overlap): one ending on every road, or the road that has none or two, choice by choice.
2. 4,000 robot seasons of the fixture reach every ending; the ending each one saw is the one a second, slower reading of the table names; no season stops without one.
3. A replay from every turn of 500 finished seasons: `save.json` and its backup of the first road have the same bytes and the same time of writing before and after.
4. Choosing the same as before in a replay gives the same season, answer by answer; choosing otherwise never brings back a word that belongs to the first road only.
5. No public type, spoken label or picture names a road he did not take, before or after the end.
6. The credits hold a rights line for every sound, voice, picture and model that is in the package, and the release check is red without one.
7. Pictures of every last scene, the credits, the epilogue's arrival and the map, in light and dark, font 1.5, reduced motion, screen reader order (`pending-build` here).

**Reads.** `CONTRACT.md` 2 to 6, `DECISIONS.md` 15, `docs/save.md` if it is there, `phase-72.md` for the case file.

**Stands on.** `SeasonState`, `EpisodeResult`, `SaveFile`, `CurrentEpisode`, `Restore`, `History`, `ReplayCodes`, `Pace.FAST`, `EpisodeEnding` (engine);
`SessionEnding`, `ColdOpen` (phone); `Roads`, `CaseFile`, `Chapters` (Phase 72); `SaveSlot`, `EndingId` (S02), `EpisodeTable` registry and `BindingFile` (S01), `P73Wiring` (S11), the
counts of S05, the pace clock of S10.

**Gives.** `EndingTable`, `Credits`, `RoadMap`; `Endings.of(season)`; `Replay.cut(first, turn)`.

**Four decisions that carry the phase**
1. *An epilogue is an episode.* Number `after + 1`, with ordinary branches for the endings. So it has a save, a history, a robot and every surface, and no code of its own.
2. *The ending is computed, never stored.* It is a function of the finished results and the table. A corrected table corrects the name; no save can disagree with itself.
3. *A replay is the first save, cut.* Take the finished save, keep the episodes before the turn, keep the journal of that episode up to the second before the answer, write the
   result into the other folder. Everything that can open a save can open it. Nothing has to know that it is a replay but the folder and the pace.
4. *The map counts, it does not tell.* "Two other ways" makes him want to know. A name or a grey box with a title would take the story away from him.

**Who.** The ring of Phase 72: A compiler and robot, B engine, C screens, the lead types, fixture, join, and of the engine 04, 05 and 19. B checks A, C checks B, A checks C and the lead.

## P73.01 [U] :script:model: Endings that read flags and settled choices

Depends on: P72.01. Builder: lead.

Files:
- `script/model/src/main/kotlin/studio/script/model/story/EndingTable.kt`
- `script/model/src/test/kotlin/studio/script/model/story/EndingTableTest.kt`

A row of an ending asks for flags, for choices he settled (episode, question, option), or both. Rows are alternatives. The table also lists the turns: the questions where the season
really forks. Room for a band of a meter is left (a field that is absent today), but a meter is not read: nobody could prove such a table.

Contract:
```kotlin
data class EndingTable(val after: Int, val endings: List<Ending>, val epilogue: Boolean = false, val turns: List<Turn> = emptyList())
data class Ending(val id: String, val name: String, val whenAny: List<Row>)
data class Row(val flags: FlagExpr? = null, val chose: List<Settled> = emptyList())
data class Settled(val episode: Int, val interaction: Int, val option: Int)
data class Turn(val episode: Int, val interaction: Int, val roads: Int)
fun of(flags: Set<FlagId>, settled: Set<Settled>): Ending?
```

Done when:
- [JVM] EndingTableTest: flags alone, a choice alone, both; two that hold give none; an empty row is the only ending; absent fields take no room

## P73.02 [U] :script:compiler: The table a writer can read

Depends on: P73.01, S01's binding files. Builder: lead (A checks).

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/{EndingsReader,EndingRows,OtherRows}.kt`
- `docs/bindings/endings.md`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/EndingsReaderTest.kt`

`book/endings.toml`: `after`, `epilogue = true`, `[[ending]]` with `id`, `name`, `when = ["KEY-DOOR", "chose e4 · <question> · <option>"]` where the rows are alternatives and a comma inside a row means "and".
The table and the credits stand whole in the packs from `after` on and in none before (decision 40), so the first evening does not know that there are several ends.
The last row may be `otherwise`: it is what no other row takes, and the compiler writes it out in full, so the pack has no special case. Faults with their line: an unknown flag, one nobody sets, a question or option that is nowhere, a
meter (with the sentence why not), two endings of one name.

Done when:
- [JVM] EndingsReaderTest: a good table, one with `otherwise`; seven faults with their lines; without the file the pack keeps its bytes

## P73.03 [U] :script:compiler: One ending on every road

Depends on: P73.02, P72.03 (`Roads`). Builder: lead (A checks).

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/EndingProof.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/EndingProofTest.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/report/EndingReport.kt`
- `script/cli/src/test/kotlin/studio/script/cli/EndingsCommandTest.kt`

Walk every road to the end of the last episode, watching only what the table reads. For each set of facts that can really stand there: one ending, no more, no less. A hole or an overlap is a fault that shows one road, choice by choice, in the words of
the script. An ending no road reaches is a fault too. When the walk would grow past its limit the fault says so; it never passes silently.

For Phase 75 (decision 35) `studio endings <title> --json` writes `build/reports/season/endings.json` in the one form of P75.02: `title`, `hash` (SHA-256 of the
built `index.json`), `seen` (how many sets of facts at the end were looked at), `faults` with `kind`, `id`, `episode`, `what` (`no_road`, `hole`, `overlap`, `too_many`),
and `numbers` with the roads of each ending as `roads_<id>`. Ids and numbers only, no sentence of the story, no example road.

Done when:
- [JVM] EndingProofTest: sound; a hole; an overlap; an ending nobody can reach; two flags that never stand together are not reported as an overlap; the same verdict as counting every road by hand on three small seasons
- [JVM] EndingProofTest: the json of a sound season and of one with a hole, byte for byte, and it holds no text with a space

## P73.04 [U] :engine: Which end is his

Depends on: P73.01. Builder: lead.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Endings.kt`
- `engine/src/test/kotlin/studio/engine/ending/EndingsTest.kt`

`Endings.of(table, season)` reads the results of all episodes up to `after`: the flags of the last carry and the option of every settled question. Before the last episode is finished there is no ending, and no public type says that there will be
several. If a table is unsound in spite of the proof the season ends plainly, with its last lock and without a name. The engine keeps no log; the compiler refuses such a table (P73.02) and the robot plays every road to its end (P73.23).

Done when:
- [JVM] EndingsTest: every ending of the fixture; a season cut one answer before its end has none; a corrected table corrects the name of an old save; an unsound table ends quietly

## P73.05 [U] :engine: What comes after the last lock

Depends on: P73.04. Builder: lead.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Afterwards.kt`
- `engine/src/test/kotlin/studio/engine/ending/AfterwardsTest.kt`

One value says where he is: `STORY`, `CREDITS` (the season is over, the credits have not run), `WAITING` (the epilogue's first message lies on the dark phone), `EPILOGUE`, `OVER` (everything is told, the map is open). It is derived from the results and from one remembered
fact, whether the credits were seen. A title without a table goes from `STORY` to what it does today. A season that gets more episodes in an update after he has finished is not `OVER` any more only when the table's `after` moved, or when the update gives it the epilogue that it did not have: then somebody writes once more, and that is meant.

Done when:
- [JVM] AfterwardsTest: every step forward and none back; killed at each step and opened again; a title without a table is as before; an update that adds an ending changes nothing for a player who is `OVER`

## P73.06 [U] titles: A small season with four ends

Depends on: P73.03. Builder: lead.

Files:
- `titles/_fixtures/p73/**`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/FourEndsTest.kt`

Four short episodes and an epilogue. Two flags and one settled choice make four ends, one of them `otherwise`. The last scenes: a paper that lies open, a clip, a place, a conversation that stops in the middle. In the epilogue one contact writes on three roads and never on the
fourth. Three turns. Credits with voices, music, pictures and one very long name. Dull words. `p72` stays as it is.

Done when:
- [JVM] FourEndsTest: it compiles, the proof holds, and three spoiled copies fail with the message the writer needs

## P73.07 [U] :script:compiler: Every ending has a last scene

Depends on: P73.03. Builder: lead (A checks).

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/LastScenes.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/LastScenesTest.kt`

For each ending the rows that only its roads show, from the last fork to the lock, are its last scene. The report for the writer lists them: how long, on which surface, with which last sentence. Faults: an ending whose last scene is empty on one of its roads (it is only a name), and a question in a last scene that
the player could get wrong. That covers the paper he never held too (G64): the only row that asks for a thing in his hand is a proof, and none stands there. A tool in which he has
to find something is one too, even with a single right option: every other touch is a miss. What the
script shows, it sends in the same row. A warning when two endings share their last sentence. A clip or paper without a file is told by `studio missing` (S04), not twice.

Done when:
- [JVM] LastScenesTest: four scenes of the fixture; an empty one; one that is empty on one road only, named with that road; one with a tool in it; two that close with the same words; the page byte for byte

## P73.08 [U] :ui:phone: The last second

Depends on: P73.05. Builder: C.

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/LastSecond.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/LastSecondState.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/lock/LastSecondShotsTest.kt`

The last thing he looked at stays until he lets go of it: a paper until he lays it down, a clip until its last frame, a place until he turns away. No sound of the phone cuts in. Then the screen goes dark in 900 ms, and it stays dark. Nothing is
offered. After three seconds, or at a touch, the credits begin. No line says "The End", none names the ending. A screen that goes dark and says nothing is a crash to
somebody who cannot see it: the screen reader says once that the screen is dark and that the names follow.

**Decided** (new crew, 29 December). *The writer's last line stays his.* The line behind `!` comes on the lock as on every evening, held as long, but no "Continue" stands under it: the lock goes dark by itself.
*Where it lives:* `sessionEnding`, the one place that already knows the end of an evening. It asks `SessionState.afterwards(creditsSeen)`; a title without a table never sees any of this and keeps its pictures.
*Killed in the dark:* the evening is over in the save, so he comes back into the dark at once and not into the lock again. *The reader:* the dark is one node over the whole screen with one sentence ("The screen is dark. The names
follow."), polite when it appears. Nothing is remembered about it: whoever comes back after a restart cannot know where he is, and must be able to find the sentence. This replaces "not again after a restart".
*Touch:* none counts while it grows dark; after that every touch, key and the reader's double tap begins the names. Back does nothing in the dark and never leaves the title by accident.

Done when:
- [JVM] an open paper, a playing clip and an open place each hold the dark back; a call, a battery warning or a notification of the story cannot come in; killed in the dark he comes back into the dark; the screen reader is told once and not again after a restart
- [SHOT] the four last scenes of the fixture, the dark, reduced motion, the longest captions in Hindi at font 1.5 on 360 dp

## P73.09 [U] :engine: Weeks later, on the same phone

Depends on: P73.05. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Epilogue.kt`
- `engine/src/test/kotlin/studio/engine/ending/EpilogueTest.kt`

The epilogue starts as any episode does, from the carry, with its own date. Everything of the season is still in the phone and can be read: threads, papers, pictures. He can write where the script lets him. It is not counted as a chapter and no recap comes before it. If it is not in the package
the season is `OVER` after the credits.

Done when:
- [JVM] EpilogueTest: on every ending the history of the season is complete behind the epilogue's first row; a missing pack; a save made in the middle of it opens there

## P73.10 [S] :script:compiler: Who never writes again

Depends on: P73.03. Builder: A.

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/Silences.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/SilencesTest.kt`

`silent = ["<contact>"]` on an ending: on the roads that end there this person writes nothing, calls nobody, posts nothing and is not "typing" from the last scene to the end of the epilogue. One slip here breaks the end, and no reader of the script sees it, because the line may stand in a branch three pages away.
The same check takes a mark in the middle of the season: somebody died, fled or was arrested, and is silent from there until a second mark brings him back. A dead man who writes on one road in twenty is what nobody finds by reading.

Done when:
- [JVM] SilencesTest: a message, a call, a post, a reaction and a status line of the silent contact are found on the road that has them and not on the others; silent from a mark in the middle, and free again after the mark that brings him back

## P73.11 [U] :ui:phone: The phone lights up once more

Depends on: P73.05, P73.09. Builder: C.

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/OnceMore.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/lock/OnceMoreShotsTest.kt`

After the credits the phone lies there dark. Two seconds, then one short vibration and one message on the lock, with a new date. He may take it, or put the phone away; then the title in the library carries nothing but a small dot, and the message is still there next week. No button names an epilogue.

**Decided** (new crew, 29 December). *The library must not tell it first:* "Continue" with the epilogue's name would give the surprise away, so the title page says nothing of an episode behind `after` while he is `CREDITS` or `WAITING`; the small dot is all.
*Killed inside the epilogue* he opens there; killed on the lock he finds the message lying there, without a second vibration.

Done when:
- [JVM] it arrives once, also after a restart; the date on the lock is the epilogue's; leaving and coming back keeps it; [SHOT] the lock on two endings, the dot in the library, reduced motion

## P73.12 [S] :script:compiler: Everybody who made it

Depends on: S01's binding files. Builder: lead (A checks).

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/CreditsReader.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/bind/CreditsReaderTest.kt`

`book/credits.toml`: `[[section]]` with `title` and `[[section.line]]` with `name`, `role`, `rights`, `covers = ["audio/voice/e1/*", ...]`. Every sound, voice, picture, clip and model in the package has to be covered by a line, or be listed as made by us. The names of the owner's real people come from the owner; an empty name is a warning
in a draft and a fault in a release.

Done when:
- [JVM] CreditsReaderTest: a file nobody covers is named; a pattern that covers nothing is named; an empty name in draft and in release; the order of the file is the order of the roll

## P73.13 [U] :ui:kit: A roll that knows how long it is

Depends on: P73.01. Builder: C.

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/components/CreditRoll.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/components/CreditRollTest.kt`

Pure state, no Compose in it. The roll moves at the speed of reading: a line stays on the screen at least five seconds at font 1.0, a season of 40 lines runs about 70 seconds. It starts and stops softly. A finger takes it, moves it both ways and lets it go; it goes on after a second. A tap on "Skip" is
possible from the first frame. Its place is a function of the time, so a dropped frame never shows as a jump. One tap stops it and one lets it go on, for whoever reads slowly or cannot hold a finger there.

Done when:
- [JVM] CreditRollTest: the place at any millisecond; taken, thrown, let go; stopped with a tap and not going on by itself; font 1.5 runs longer and not faster; leaving and coming back goes on; the end is reached exactly once

## P73.14 [U] :ui:phone: The names

Depends on: P73.13, P73.08. Builder: C.

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/lock/CreditsScreen.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/lock/CreditsShotsTest.kt`

In the hand of the title: its colours, its type, its last wallpaper very dark behind them, like the list of contacts of a phone that has been handed in. The name large, the part small above it, the rights line smallest. One moving layer, no blur, nothing laid out while it moves. For the screen reader it is a plain list with
headings and does not move, and with reduced motion everybody has this still list at once. The same screen opens from the settings page of the title, where it stands still.

**Decided** (new crew, 29 December). *Mounted, or not built (94):* the test plays `p73` through the app's own phone from the last lock to the last name. *Seen* is one intent that sets `Player.creditsSeen`; it is sent when the roll
ends or is skipped to its end, never when it begins, so whoever is killed in the names gets them again from where they stood (`shareAt`, `rememberSaveable`) or from the first. *Two titles:* the names come from the pack that has just ended and
from nowhere else; the test opens two titles one after the other. After the names `WAITING` and `OVER` lead back to the title until P73.11 stands.

Done when:
- [SHOT] first lines, a section change, the very long name, font 1.5 in Hindi, the still list of reduced motion, light title and dark title; [JVM] the reader's order equals the file's; [DEV] 70 seconds without a dropped frame

## P73.15 [U] :script:compiler: Where the season really forks

Depends on: P73.02, P73.03. Builder: A.

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/TurningPoints.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/TurningPointsTest.kt`

A turn is a question whose options lead to different rows later than its own reply: in a later episode, or in the ending. The compiler finds them all and ranks them by what hangs on them: the ending first, then the number of rows that differ. The writer may add or strike one (`[[turn]]`, `not = true`). At most
twelve go into the table, spread over the season. `roads` counts the options that lead to different futures, not the options.

Done when:
- [JVM] TurningPointsTest: three turns of the fixture; two options with one future count as one road; a question that only changes its own reply is no turn; a struck one stays out

## P73.16 [U] :engine: His road

Depends on: P73.15, P72.13. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/ending/RoadMaps.kt`
- `engine/src/test/kotlin/studio/engine/ending/RoadMapsTest.kt`

`TitleSession.roadMap(frame)`: only when he is `OVER`; before that it is null, and nothing else says there will be a map. Each turn: the question and his answer as they stood there, the day, how many roads went on. A turn he never came to is not on it and is not counted anywhere. A sealed answer has been opened by now
and appears with its words.

Done when:
- [JVM] RoadMapsTest: null at every step before the end; the words are found in the journal; a turn on a road he did not take is absent; no label of another option appears in the whole object, searched as text

## P73.17 [S] :engine: And how many did as he did

Depends on: P73.16, S05's counts. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Alike.kt`
- `engine/src/test/kotlin/studio/engine/ending/AlikeTest.kt`

A share in a hundred for his own answer, never for another one. Only when he said yes to sharing, only when at least fifty answered at this turn and five on each road that is counted, rounded to five. Nothing is asked from a server at that moment: the counts are a small file that came with the package or
with the last update. Today there is none, and then the line is not there.

Done when:
- [JVM] AlikeTest: 49 and 50; a road with four; without his yes; rounding never says 0 or 100; without a file nothing is shown

## P73.18 [U] :apps:casefile: The map

Depends on: P73.16. Builder: C.

Files:
- `apps/casefile/src/main/kotlin/studio/apps/casefile/road/{RoadState,RoadPage}.kt`
- `apps/casefile/src/test/kotlin/studio/apps/casefile/road/RoadPageTest.kt`

The last page of the case file, and only after the end. One line runs down through the days; at a turn it bends, and other lines leave it into the dark, as many as there were, without a name. At the bend his own bubble with what he said. At the foot the name of his ending: this is where he reads it for the first time. A tap on a
bend opens that evening as it was, and there "Live it again from here". Nothing says how many endings there are.

Done when:
- [JVM] the place is kept; the reader hears "Day four. You were asked … You said … Two other ways went on."; [SHOT] three and twelve turns, one bend open, font 1.5 in Hindi, dark and light

## P73.19 [U] :engine: The second before the answer

Depends on: P73.05. Builder: lead.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Cut.kt`
- `engine/src/test/kotlin/studio/engine/ending/CutTest.kt`
- `engine/src/test/kotlin/studio/engine/ending/SecondRoadTest.kt`

`first.cut(title, pack, turn, now)`: the results before the turn's episode stay, the journal of that episode is kept up to the input that answered, the director stands where the question had just been shown. It is an ordinary save. When the pack no longer fits the old road the cut is not `exact`: it starts at the
beginning of the episode, and he is told so in one sentence. It returns nothing for a turn he never reached.

Contract:
```kotlin
internal data class Cut(val file: SaveFile, val exact: Boolean)
internal fun SaveFile.cut(title: TitlePack, pack: EpisodePack, turn: Turn, nowMs: Long): Cut?
```

Done when:
- [JVM] CutTest, SecondRoadTest: from every turn of 200 finished seasons (three titles; what plays on to the end of the season does so from 36 of them) the cut opens with the question on the screen and every earlier row in its place; giving the same answers reaches the same results, field by field; a changed pack falls back to the episode's beginning

## P73.20 [U] :engine :app: In another drawer

Depends on: P73.19, S02's `SaveSlot`. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/ending/ReplayDrawer.kt`
- `engine/src/test/kotlin/studio/engine/ending/ReplayDrawerTest.kt`
- `docs/decisions/ADR-3073-a-second-road.md`

The replay lives in its own folder with its own save and backup. The store of the first road is opened for reading only, by a type that has no way to write. One replay at a time; beginning another one while one is unfinished asks first. A short list beside it keeps which endings he has reached; it is written when a
replay ends and holds ids only. "Delete my progress" empties both. The system's backup takes both.

Done when:
- [JVM] ReplayDrawerTest: bytes and time of writing of the first save and its backup are the same after a replay was begun, played, killed, finished and deleted; two replays one after the other; a full disk leaves the first road untouched and says so

## P73.21 [U] :engine: What he has lived goes by

Depends on: P73.19, S10's pace clock. Builder: B.

Files:
- `engine/src/main/kotlin/studio/engine/ending/Lived.kt`
- `engine/src/test/kotlin/studio/engine/ending/LivedTest.kt`

In a replay the rows he saw on his first road come at `Pace.FAST`, photographs and voice notes included; the first row that is new comes at the pace of the story, and from there it stays so until twenty known rows have passed in one piece. A question he has answered before waits as long as he likes, shows no sign of his old answer and never
answers itself. He can switch it off, and a scene the writer marked is never hurried.

Done when:
- [JVM] LivedTest: known, new, known again; the same road twice takes under a fifth of its time; the first new row is never hurried; no field of the public state tells what he answered before

## P73.22 [U] :apps:casefile :ui:hub: Living it again

Depends on: P73.18, P73.20. Builder: C.

Files:
- `apps/casefile/src/main/kotlin/studio/apps/casefile/road/AgainPage.kt`
- `ui/hub/src/main/kotlin/studio/ui/hub/ReplayCard.kt`
- `app/src/main/kotlin/studio/app/book3/P73Wiring.kt`
- `apps/casefile/src/test/kotlin/studio/apps/casefile/road/AgainTest.kt`

One sentence before it starts: "Your first road stays as it is." In the library the title then has two entries, his road and "again, from day four", each opening where it was left. When the second road ends he sees its end, no credits a second time (they are one tap away), its own epilogue, and the map now has two lines. No other place in the
phone reminds him that he is playing again.

Done when:
- [JVM] AgainTest: begin, leave, open the first road, come back; begin a second replay over an unfinished one; [SHOT] the sentence, the two entries, the map with two lines

## P73.23 [U] :sim: Every end, every turn

Depends on: P73.06, P73.21. Builder: A.

Files:
- `sim/src/test/kotlin/studio/sim/EndingCampaignTest.kt`
- `sim/src/main/kotlin/studio/sim/Afterlife.kt`

4,000 seasons to the end and through the epilogue, then for 500 of them a replay from every turn, once with the old answers and once with new ones. The ending is compared with a second reading of the table, written from the rule and not from the code.

Done when:
- [SIM] EndingCampaignTest: every ending reached at least 100 times; no season without one; old answers, old season; a rule of the table broken on purpose turns it red; the whole thing under a minute on this computer

## P73.24 [U] The player's walk

Depends on: all before. Walker: A, who built no screen.

From the last question of the fixture to the map and back into a turn, on two different ends, as a stranger would: with the finger, then with the screen reader, then at font 1.5 with reduced motion. What did he feel in the dark? Did he understand that the message was for him? Did he want to go back?

Done when:
- [SHOT] a strip of the whole way; [DOC] what was wrong, in his words, and what was changed; [DEV] on a phone

## P73.25 [S] The gate of the phase

Depends on: P73.24. Builder: lead.

Files:
- `docs/book3/phase-73-report.md`

Done when:
- [BUILD] every check of the exit gate with its number, or its honest mark; `joined` merged, both sides' tests run; [DOC] the report on one page

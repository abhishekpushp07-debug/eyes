# Phase 59 · Paper as an object

**Goal.** A story of this kind is argued with paper, and paper is a thing: it has a hand, a machine, a fold, a tear. The player lifts a
page off the screen, holds it against a lamp, lays it beside another, and says "one hand" or "one machine" because he saw it.

**The second.** He tilts the phone. The light goes flat across the page, and the words that were written on the page above it stand up out
of the paper. Nobody told him to tilt.

**After this phase.** Every paper in Files can be lifted: turned to a low lamp and held up to the light, with or without a question. Six
questions can be asked of paper: same hand, same machine, what is pressed into it, what is inside it, which piece fits, what is covered.

**Exit gate** (the plan's PROOF, on `titles/_fixtures/p59`; the mini title is not grown):
1. Two hands are told apart from three declared traits, by the robot and through the interface.
2. A torn page is fitted, and the fit yields its pin.
3. The lit page and its three stills give the same answer in every tier: one function decides, and every declared side is measured in the picture.
4. Every paper tool can be played to its right answer with the screen reader's actions alone.
5. A pack without a table "papers" is unchanged byte for byte, and all its questions look as before.

**Reads.** `survey/media-render.md`, `survey/apps-surfaces.md`, `docs/bindings.md` for `compare`, `cross`, `doc`.

**Stands on.** Book 1: `Target.Hotspot/File/Against`, tool `compare` with its forms (`surfaces/compare`), `ComparisonPaper`, `TypedPage`,
`DocTemplates`, `ZoomState`, `ImageSlot`, the effect registry of `:render:fx`, `SensorManager` through `:platform`. Foundation of Book 3:
`EpisodePack.tables` and `SetOf` (S02), `EpisodeTable` and target heads (S01).

**Gives.** `studio.script.model.story`: `PaperTable`, `PaperSheet`, `PaperFeature`, `TypeHabits`, `PaperRelief`, `PaperLayers`, `TornEdge`,
`PaperFolds`, `PaperBar`. `studio.ui.phone.paper`: `PairStrip` (S04, S14), `LampState`. `studio.engine.paper.Papers`.

## The design in ten lines

- **The page is drawn from the same numbers the player compares.** A machine that sinks its e is drawn with a sunken e. A hand's traits come
  out of the script that drew it. Nothing can be true in the table and false in the picture.
- **The value of a trait never leaves the engine.** The tool gets names, looks and places. The binding says `same(note-a, note-b, 3)`; the
  compiler works out which traits agree. The writer never lists an answer twice and never by hand.
- **No new tool kind and no new target.** Six forms of `compare`. Answers are `Against(same | apart, SetOf(places))`, `Hotspot(paper, place)`,
  `File(paper)` and `Against(word, Hotspot(paper, bar))`. So misses, the late option list and the journal work as they do today.
- **One lamp.** A disc the finger drags; tilting moves the same lamp; stills are three stops of it. `PaperRelief.shown(lamp)` decides for all.
- **A wrong piece does not snap, and nothing says "wrong".** He sees the light between the edges. That is the whole feedback.
- **A letter is lifted, not ticked.** What he taps is cut out of the page and laid on a strip, one beside the other, as an examiner does.
- **A bar is counted from the text he sees.** The covered word is nowhere in the pack.
- **Folding and fitting are 2D** with a perspective turn of flat panels. A paper costs no model file. See ASK on the hand page.
- **Every mark has words.** `look` describes what is seen and never judges, so the screen reader plays the same game.
- **Too few is not a miss.** Fewer places than an answer takes cost nothing, and the tool says how many it takes.
- **What speaks against him refuses nothing.** He may lay down every mark he saw. The right word is right as soon as enough of them say it.

## P59.01 [U] :script:model: What a sheet of paper carries besides its words

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/story/PaperTable.kt`, `PaperLight.kt`, `PaperEdges.kt`
- `script/model/src/test/kotlin/studio/script/model/story/PaperTableTest.kt`

The frozen types of this phase and the typed reader of table "papers". A broken record is left out and the page opens as a plain page.

Done when:
- [JVM] PaperTableTest: a full sheet survives the table; a contradicting record names its part; overhead shows no dent and three stops agree
  with a free lamp; only the other half closes; thirds go into the long envelope and not into the small one; bars are measured from text

## P59.02 [U] :script:compiler: The paper block and its checks

Depends on: P59.01, S01's `EpisodeTable`

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/paper/PaperRules.kt`, `PaperQuestions.kt`, `PaperChecks.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/paper/PaperRulesTest.kt`

A pure function from `[papers.<file>]` records to table "papers" or problems. The writer's form is short: `[[papers.note-a.features]]`,
`[papers.slip.machine]`, `[papers.pad.relief]`, `[[papers.pad.relief.dents]]`, `[[papers.list.layers.layers]]`, `[papers.page.torn]`, `[papers.page.folds]`. Checks: the file exists (`BIND_PAPER_UNKNOWN`); the sheet has
no fault, and the problem names file, part and line (`BIND_PAPER_INVALID`); a stranger's piece must stay open by three times
`TornEdge.CLOSED` at every slip up to a tenth (`STORY_PAPER_FALSE_FIT`); a folded sheet of the episode goes into at least one envelope if there are any.

Contract:
```kotlin
internal object PaperSpec { fun read(blocks: List<BindingBlock>, files: Set<AssetId>): Outcome<Map<AssetId, PaperSheet>> }
```

Done when:
- [JVM] PaperRulesTest: a good block of each kind gives the sheet; one test for each problem with its line; two strangers with nearly the same tear are refused

## P59.03 [U] :script:compiler: The ground of an answer is worked out, not written

Depends on: P59.02, S02's `SetOf(items, enough)`

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/paper/PaperGround.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/paper/PaperGroundTest.kt`

`same(a, b, n)` gives `Against(same, SetOf(places on b that agree, n))`, `apart(a, b, n)` the places that differ. Fewer than n such traits is
`STORY_PAPER_NO_GROUND`: the player could never prove it. n is at least 2: one letter proves nothing.

Contract:
```kotlin
internal fun paperGround(head: String, argument: String, sheets: Map<AssetId, PaperSheet>): Outcome<Target.Against>
```

Done when:
- [JVM] PaperGroundTest: four of five agree and n is 3: the target holds the four; the disguised trait is not in it; n 5 is refused; the second
  name is the later paper, on which the places lie, and a question whose answer names them the other way round is told so at its line

## P59.04 [U] :engine: What a question about paper may see

Depends on: P59.01

Files:
- `engine/src/main/kotlin/studio/engine/paper/Papers.kt`
- `engine/src/test/kotlin/studio/engine/paper/PapersTest.kt`

The one public object of this phase in the engine. `sheet` gives a revealed paper, `question` the papers of the live question. A paper that is not
yet revealed is null, for the tool and for the page. No trait value, option, result or count of right places passes.

Contract:
```kotlin
public object Papers {
    public fun sheet(session: TitleSession, frame: SessionState, file: AssetId): Sheet?
    public fun question(session: TitleSession, frame: SessionState, prompt: InteractionView): Question?
}
```

Done when:
- [JVM] PapersTest: an unrevealed paper is null; the printed form of a question holds no value of any trait; a stale frame gives null; a pack without the table gives null

## P59.05 [U] :engine: An answer about paper is a thing the player can see

Depends on: P59.04, S02's hook in `VisibleToolOptions`

Files:
- `engine/src/main/kotlin/studio/engine/query/PaperTargets.kt`
- `engine/src/test/kotlin/studio/engine/paper/PaperTargetsTest.kt`

Refuse a paper target unless every place in it belongs to a paper of this question that is revealed. Forms: hand and machine take
`Against(same | apart, SetOf(places))`; light and layers take `Hotspot`; fit takes `File`; bars take `Hotspot` or `Against(word, Hotspot)`.
The question is put wherever the phone offers an answer by itself. What a table hands in has been counted by the table before: too few places never
leave it, and it says how many it takes (P59.14, P59.16).

Contract:
```kotlin
internal fun TitleSession.visiblePaperTarget(frame: SessionState, prompt: InteractionView, target: Target): Boolean
```

Done when:
- [JVM] PaperTargetsTest: each form's own answer passes; a place of another paper, a hidden paper, an unknown word and a doubled place are refused;
  what speaks against a verdict never refuses it, and one place fewer than it takes does

## P59.06 [U] titles, :sim: Six papers and a robot

Depends on: P59.02 to P59.05

Files:
- `titles/_fixtures/p59/` (title, cast, one episode, bindings, pictures of P59.07 and P59.08)
- `sim/src/test/kotlin/studio/sim/PaperTitleTest.kt`

A small story in dull words: a parcel office, a missing signature. Six questions, one of each form, each with a wrong road that goes on. Fitting the
torn page grants a pin that the last question needs.

Done when:
- [SIM] PaperTitleTest: every road ends; the right road holds the pin of the fit; as many of the declared traits as the answer asks for are enough and one fewer is a miss; whoever lays down every mark
  that both papers show and says what is true is right

## P59.07 [U] tools: Two hands drawn by numbers

Depends on: P59.01

Files:
- `tools/assets/paper/hand.py`, `tools/assets/paper/test_hand.py`, `tools/assets/paper/README.md`

Until people write for us, a page of handwriting is drawn from strokes: slant, loop of the tail, height of the cross-stroke, pressure, spacing.
The same numbers write the picture (webp, 1,200 px, at most 90 KB) and the `[[papers.<note>.features]]` records with the place of every such letter. The two
hands must look like two people and not like one font leaned over. A README says how a real scan takes the same road.

Done when:
- [TOOL] test_hand.py: the slant measured in the finished picture is the declared one within 3 degrees for both hands; every place holds ink; two runs are equal byte for byte

## P59.08 [U] tools: What the page above left behind

Depends on: P59.07, P59.09

Files:
- `tools/assets/paper/relief.py`, `tools/assets/paper/test_relief.py`

From a sheet and the words of the page above: a height picture (512 px, at most 60 KB) and three stills, lit by the **same shader file** the phone runs,
through Skia. Every declared side of every dent is measured: the contrast in its place must be at least 1.6 times the bare paper beside it, and an
undeclared side at most 1.2 times.

Done when:
- [TOOL] test_relief.py: declared sides pass and undeclared sides stay flat; a dent that does not show is refused with its id; overhead the dents cannot be told from bare paper

## P59.09 [U] :render:fx: A lamp that lies flat

Depends on: P59.01

Files:
- `render/fx/src/main/kotlin/studio/render/fx/relief/Relief.kt`, `relief.agsl`
- `render/fx/src/main/kotlin/studio/render/fx/{Fx,FxRegistry}.kt`
- `render/fx/src/test/kotlin/studio/render/fx/ReliefTest.kt`

`Effects.RELIEF`: the page lit from a point (x, y) in the unit circle, with slopes from the height picture, warm light, soft falloff and paper grain.
At most four samples of the height picture for a pixel. Nothing allocates in the draw block. The effect stays on under reduced motion, because
it moves only with the finger; without API 33 or on a weak phone the caller shows a still.

Done when:
- [JVM] ReliefTest: the form is FULL, FALLBACK and never NONE under reduced motion; a missing shader falls back
- [SIM] the shader compiles in Skia; lamp overhead gives the sheet back within 2 of 255 on flat paper
- [DEV] 2 ms GPU time for a full sheet on the weak test phone

## P59.10 [U] :ui:phone: The strip of cut letters

Depends on: P59.04

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/PairStrip.kt`, `PairStripView.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/paper/PairStripTest.kt`

A pure state of pairs over any id, and its drawing: a tapped place is cut out of its page, grows a little, and lies down on the strip; the same trait of
the other page lies beside it. A second tap on the pair lays one cut over the other at half strength while the finger stays. Two cuts of different
traits do not hold together: the later one goes back. Taking a pair off is one tap. S04 and S14 may use it for frames and clauses.
Both cuts of a pair are laid at one scale, and one is leaned on the other instead of turned: what is alike lies alike.

Contract:
```kotlin
@Immutable public class PairStrip<T : Any> { public fun tap(id: T, second: Boolean): PairStrip<T> ; public val pairs: ImmutableList<T> ; public val open: Cut<T>? }
```

Done when:
- [JVM] PairStripTest: first left then right, first right then left, two different, twice the same, taking off; the strip never holds one trait twice
- [SHOT] strip empty, half a pair, three pairs, overlaid; 360 dp; dark and light; font 1.0 and 1.5

## P59.11 [U] :ui:phone: The lamp in the hand

Depends on: P59.01, P59.12

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/LampState.kt`, `LampView.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/paper/LampStateTest.kt`

One finger anywhere on the sheet drags the lamp, two fingers zoom and pan. Tilt adds to where the finger left it and never fights a finger that is
down. Four named stops (overhead, left, above, right) are buttons of 48 dp and the screen reader's actions. Where the phone shows stills, a finger always
leaves the lamp at one of them. When a reader user stops at a light, what can be read there is spoken once.
**Changed by decision 148:** until 30 December the stops were the only positions of a phone with stills, so tilting did nothing on the cheap phones. Now tilt moves the lamp there too.

Done when:
- [JVM] LampStateTest: a drag past the rim stays on the rim; tilt during a drag does nothing and starts from zero after it; in stills mode every drag
  ends at a stop and from there the tilt takes it on; the same path gives the same dents in both modes at every stop
- [JVM] LampHandsTest: tilt shows the same dents on a phone with and without the shader; who only hears the page finds a dent in three touches, in five at most

## P59.12 [U] :platform: Tilt that stays where you hold it

Depends on: nothing

Files:
- `platform/src/main/kotlin/studio/platform/device/HeldTilt.kt`
- `platform/src/test/kotlin/studio/platform/device/HeldTiltTest.kt`

Today's `DeviceTilt` glides back to zero in half a second, so a lamp would slide away while the hand is still. `HeldTilt` measures from the pose in which the
page was lifted: 25 degrees is the rim, 80 ms smoothing, 0.6 degrees of trembling is still. It listens only while a sheet is lifted and the app is
in front, and never under reduced motion. The rotation sensor is made with a gyroscope, which many cheap phones do not have: there the pull of the ground tells the
tilt (decision 148), and the middle is the way he holds the phone when he takes the page up. The pull is the mean of the last third of a second, taken
twice, so a bus that shakes three times a second or faster moves nothing. A slower sway moves the light: without a gyroscope nobody can tell it from the hand.

Done when:
- [JVM] HeldTiltTest: held at 20 degrees for ten seconds it stays within 1 per cent; trembling gives no change; a jump across the half turn does not spin the lamp; no listener after the sheet is put down
- [JVM] HeldTiltListenerTest: without a gyroscope the same tilt gives the same light in four poses; in a shaking bus it does not flicker; a phone that lies still asks for no frame

## P59.13 [S] :surfaces: One door for the forms of compare

Depends on: nothing

Files:
- `surfaces/src/main/kotlin/studio/surfaces/compare/ComparePlugin.kt`, `CompareForms.kt`, `CompareGestures.kt`
- `surfaces/src/test/kotlin/studio/surfaces/compare/CompareFormsTest.kt`

Split the 300-line file without changing behaviour: overlay and pick become two entries of one table from form to drawing, the paper forms are added
there. An unknown form goes to the card as today.

Done when:
- [JVM] CompareFormsTest: every form of the table is known to the compiler and the other way round; all present compare tests pass unchanged

## P59.14 [U] :surfaces: One hand or two

Depends on: P59.05, P59.10, P59.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/HandSurface.kt`, `PaperAnswer.kt`, `SheetView.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/HandSurfaceTest.kt`

Two notes one above the other (side by side from 480 dp), each moved and enlarged on its own, the strip below. A tap finds the nearest declared place
within 24 dp; a tap on nothing leaves a ring that fades and costs nothing. Two words end it: "One hand", "Two hands". Too few pairs: one line, no miss.
A touch that lifts nothing says why in a word: nothing there, already on the strip, or another letter waits. After Back the pairs and what he brought closer are as he left them.

Done when:
- [JVM] HandSurfaceTest: three agreeing pairs and "one hand" submit the declared target; two pairs submit nothing and count no miss; three pairs with the disguised letter among them are a miss
- [SHOT] opening, two pairs, after a miss; 360 dp and tall; dark and light; font 1.5

## P59.15 [U] :ui:phone: A page typed by one certain machine

Depends on: P59.01

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/MachineText.kt`, `TypedLine.kt`, `TypedSheet.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/paper/MachineTextTest.kt`

One place draws a typed page, for the reader in Files and for the tools. It shows the habits: margin, line gap, spaces after a full stop, the letter that
sinks (a twelfth of its height), the letter that prints pale (55 per cent ink), the way paragraphs are counted. The words a player can select, search and
answer with stay the script's words exactly. Black bars are drawn as ink, not as a character of the font, and are spoken as "covered, seven letters".
A letter that only one of two machines spoils is held up on the other page too, because "here it does not" is also a trace. S06 calls it in its reader.

Done when:
- [JVM] MachineTextTest: only the declared letter carries the shift; the text of a printed line equals the script's line; a page without habits is drawn as before; no letter stands under a bar
- [SHOT] four machines on one sheet: each can be told from the others at reading size

## P59.16 [U] :surfaces: One machine or two

Depends on: P59.14, P59.15

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/MachineSurface.kt`, `HabitRows.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/TypedCut.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/MachineSurfaceTest.kt`

Two pages and a list of habits that can be compared. A touched habit is shown on both pages: a ruler at the margin, a marker behind every sunken letter. The
list shows each habit cut out of both pages, says aloud what each page does, and does not say whether they agree. The player keeps the rows that agree, or that differ, and says "One machine" or "Two machines".
Two fingers make a page as large as a book, and it stays so after Back.

Done when:
- [JVM] MachineSurfaceTest: rows come from the drawn habits in a fixed order; the right rows submit the declared target; no row carries a verdict in text or semantics
- [SHOT] opening, one habit shown on both pages, three kept; 360 dp; dark and light; font 1.5

## P59.17 [U] :surfaces: Under a low light

Depends on: P59.09, P59.11, P59.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/LightSurface.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/LitSheet.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/LightSurfaceTest.kt`

The page and the lamp, nothing else. No hint that there is something to find beyond the question itself. What stands up out of the paper can be touched and
used as the answer. The shader's picture and the stills change without a jump: the still of a stop is what the shader shows at that stop.

Done when:
- [JVM] LightSurfaceTest: on both roads the same dent can be touched at the same stops and submits the same target; overhead nothing can be touched
- [SHOT] overhead, left, above, right, as stills and through the shader; dark and light

## P59.18 [U] :surfaces: Held to the light

Depends on: P59.11, P59.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/LayerSurface.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/paper/HeldSheet.kt`, `BackLamp.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/LayerSurfaceTest.kt`

A slider raises the lamp behind the page. The paper glows, and each layer comes at its own strength: a watermark early, a second ink later, a rubbed-out line last.
Pictures lie over the page with multiply and screen; only alpha changes while the finger moves.

Done when:
- [JVM] LayerSurfaceTest: a place answers from half strength on and not before; the slider's screen reader steps of ten name what comes up, once
- [SHOT] 0, 40, 70 and 100 per cent; dark and light

## P59.19 [U] :surfaces: The other half

Depends on: P59.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/TornSurface.kt`, `TornPose.kt`, `TornDrawing.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/TornPoseTest.kt`

The held piece above, other pieces in a tray. A chosen piece lies a little askew; one finger moves it, two turn it. Let go near the held piece, it is
pushed up until the first teeth touch, and then turns by itself until it sits as well as it can: a hand does that without thinking. The true half closes
with a small tick and the writing runs across the tear. A stranger stays where the teeth stop it, with light between. One action, "Lay it against the
tear", does the same as the drag. The confirm word appears for any piece that lies against the held one.
The words tell first how a piece lies, crooked or beside its place, and only of one that lies straight where the light shows.

Done when:
- [JVM] TornPoseTest: the true half closes from every start within reach; no stranger ever closes; pieces never overlap; the one action alone reaches the fit
- [SHOT] tray, askew, touching with light between, closed; 360 dp; dark and light

## P59.20 [U] :surfaces: Folded for one envelope

Depends on: P59.19

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/FoldSurface.kt`, `FoldPose.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/FoldPoseTest.kt`

The letter shows its creases. A tap on a crease folds that panel over (220 ms, at once under reduced motion). The packet is drawn at its real size beside envelopes of
real size and is pushed into one: it goes in, or it stands out by the millimetres that are too many.

Done when:
- [JVM] FoldPoseTest: folding in any order ends in the same packet; what goes in is exactly what `PaperSize.holds` says; half-folded sheets go into nothing
- [SHOT] open, one fold, packet, in, standing out; 360 dp

## P59.21 [U] :surfaces: The covered word

Depends on: P59.13, P59.15

Files:
- `surfaces/src/main/kotlin/studio/surfaces/paper/BarSurface.kt`, `BarRuler.kt`
- `surfaces/src/test/kotlin/studio/surfaces/paper/BarSurfaceTest.kt`

A touched bar shows its measure in letters of that page. A word from the question's list can be laid over it: letters stand out, or black remains. With two copies of
one paper run in step, the same line of both under each other; a bar that one copy has and the other has not is simply there to be seen. The count of bars is written under each copy.

Done when:
- [JVM] BarSurfaceTest: words that are too long and too short show the difference; bar and word submit the declared target; a covered word is found nowhere in what the screen says
- [SHOT] one copy with a measured bar, a word too long, two copies; 360 dp; font 1.5

## P59.22 [U] :apps:files: Lifting a paper off the screen

Depends on: P59.11, P59.15, P59.17, P59.18

Files:
- `apps/files/src/main/kotlin/studio/apps/files/paper/LiftedPaper.kt`, `PaperInHand.kt`
- `app/src/main/kotlin/studio/app/book3/P59Wiring.kt` (its pictures and the tilt of the phone)
- `apps/files/src/test/kotlin/studio/apps/files/paper/LiftedPaperTest.kt`

Every page and every picture in Files has one quiet word at its foot, "Lift". It is there on every paper of the episode, also on those with nothing in them, because a word that
appears only on the important ones would be a hint. Lifted, it takes the low lamp and the light behind, and lies under a lamp that shows nothing yet. What a player finds there is read
out and stays in the player's own head: a mark has no line number, so the notebook cannot hold it. It is handed in where the story asks for it, on the table of P59.17 and P59.18.
The reader itself belongs to S06: the word at the foot of its pages comes with docs/book3/hand/s07-files.patch, and so does LiftFromReaderTest.

Done when:
- [JVM] LiftedPaperTest: every paper offers the action, none says whether something is there; closing gives back the scroll position
- [SHOT] lifted under a low lamp and held to the light; dark and light

## P59.23 [S] :script:model, :surfaces: The words, in three languages and aloud

Depends on: P59.14 to P59.22

Files:
- `script/model/src/main/kotlin/studio/script/model/words/P59Words.kt` (S11's slot, prefix `paper.`)
- `surfaces/src/main/kotlin/studio/surfaces/coach/CoachedSurface.kt` (silent for paper: each table names its first touch itself)
- `surfaces/src/test/kotlin/studio/surfaces/paper/PaperReaderTest.kt`, `PaperWordsTest.kt`

Done when:
- [JVM] PaperReaderTest: each of the six forms is played to its right answer by semantics actions alone; every key exists in Hinglish, Hindi and English
- [JVM] PaperWordsTest: no line of the tools contains a verdict, in none of the three languages, and the line of the first touch says what to do and never what is there

## P59.24 [U] titles: Somebody who did not build it uses it

Depends on: all before

Files:
- `docs/book3/phase-59-walk.md`
- `engine/src/test/kotlin/studio/engine/paper/PapersBudgetTest.kt`

One player's walk through the fixture from its first line to its last by somebody who built none of it, on the joined branch, through the real interface, once by hand and once by
screen reader actions. What he did not understand without being told is a fault, not a remark. The made-up big episode is opened once with a table of 40 papers: a page opens in under 100 ms of our own work.

Done when:
- [DOC] the walk with every hesitation and what was changed; [JVM] the number for 40 papers

## P59.25 [S] titles: Phase 59 gate

Depends on: all before

Files:
- `docs/book3/phase-59-report.md`

Done when:
- [BUILD] the exit gate line by line with numbers; detekt, ktlint, purity, genericity, mount and seams for what changed; a pack without papers unchanged byte for byte
- [DOC] what is there, what is measured, what waits for a phone, for real handwriting and for the story

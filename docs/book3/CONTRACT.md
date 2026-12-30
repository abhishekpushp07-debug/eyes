# Book 3 · the contract

Taken by the CTO on 29 December 2026 from read-only surveys of the code (`survey/`) and the count in `NEEDS.md`. It decides who owns which seam, so
that fifteen branches join without a fight. A decision here stands until this file changes. Think one is wrong: build on it,
and write the better one with its reason under `ASK`.

## 1. The ground

- Base: `studio/e-23-24` @ `0b7fc8f42`, the newest joined code of Book 1. Crews branch from `book3/joined`.
- Book 1 is open (551 of 625 pockets done, 27 wait for a phone, 47 wait). Its gate is red for its own reasons: compare before
  and after, never "green or not".
- Book 2 is isolated drafts under `proposals/book2/<LETTER>/P..` on nine branches that still move. Read them only at these
  commits: a `da5e836a6`, c `ecc10c2f8`, d `b81431af3`, f `5611637f0`, g `2cb922c15`, h `63a222fad`, j `7ae4e2c33`,
  k `58c285007`, l `bea42dd1e`. None passed a gate. The sealed contracts of Book 2 (`tools/book3/book2.sh`) win over drafts:
  same package, same names, same shape. A type you seed from there gets one line in section 7 through `ASK`.
- Line numbers in `survey/` belong to the base commit.

## 2. The foundation, first of all

Nothing else touches a shared file before it is joined. Four crews build it at once, on files that do not meet, in small
commits titled `P52.01`, `P51.01`, `P65.01`, `P54.01` and on. S11 joins each piece within minutes. Everyone else writes work
orders and pure new files meanwhile.

**S02, model and engine.** One pack minor, one save format, for the whole book.
- `EpisodePack.tables` and `TitlePack.tables`: `Map<String, JsonObject>`, `@IntroducedAt`, `@EncodeDefault(NEVER)`, empty by
  default. Every Book 3 phase keeps its data there under its own table name and publishes one typed reader in
  `studio.script.model.story`, one file per phase. `StructureHash` covers a table only when it is not empty, so old packs keep
  their hash. What only changes the picture stays in `direction["<table>.<id>"]`.
- Ids in the kernel: `PhoneId`, `FactId`, `EndingId`. The Book 3 `ProblemCode` names (`BIND_` or `STORY_`, never `PARSE_`,
  `SEMANTIC_`), all in one go.
- All new targets in one go, one file each: Book 2's own (`Phrase`, `SetOf`, `Nothing`, `Details` of P26.05, `Control` of P27.07,
  `Moment`, `Stretch`, `RegionAt` of P48.13) and Book 3's `Contact`, `Span`, `Detail`, `Clauses`, `Post`, `Comment`. Every target must
  match itself: the robot submits the declared one.
- `internal object ToolKinds { argued; counted; roaming }`, read by `ResolveTool`, `ArgumentView`, `VisibleToolOptions`,
  `ArgumentLinks` and `InstalledSurfaces` in place of their string lists. A tool that is missing there refuses right answers.
- `SessionStoryIndex`: one fold from item to op, rebuilt by replay. Phases 52, 53, 61, 67 and 72 read it; no second fold.
- One shared set of silent pill kinds in `Attention.kt`.
- `SaveFormat` 2 to 3 once, identity migration, new v3 fixtures, v1 and v2 never rewritten. Optional fields for everybody: phone
  last looked at, row pins, watched posts, place in a reel, answers of the nightly question if they are not story. Name what you
  need under `ASK` in your first hour.
- `SaveSlot` (`Main`, `Replay`) as a type. Phase 73 fills it.
- The ceiling of public engine types goes from 90 to 120 by ADR-3051, with the reason. Still: one public object per phase,
  results nested, everything else internal.
- Pure splits, no change of behaviour, of the files that stand at 285 to 300 lines: `World`, `WorldHash`, `SessionActor`,
  `Selectors`, `Lexicons`, `InstalledSurfaces`, `RootHost`.

**S01, compiler.** `TableSpec`, `EpisodeTable`, `SeasonCheck` registries, so that a crew adds one file and one line; `BindingFile`,
`Binder` and `Lowering` split first; heads in `TargetBinding` for the new targets; `book/*.toml` accepted once by
`TitleWalker`, `ManifestReader` and `StudioTitlePackPlugin`, plus asset kinds `clip`, `place`, `bench`; `MoveSource` in `:sim`.

**S11, build.** Empty modules `:media:video`, `:apps:calls`, `:apps:photos`, `:apps:social`, `:apps:casefile`, `:desk`, `:panel` in
settings, `modules.toml`, purity and app wiring, one ADR for all; `PluginWiring` split so that each phase owns `app/.../book3/P52Wiring.kt`
and so on; lexicon keys by prefix, one file per phase; the release check derives forbidden fixture ids from folder names; the
ledger check reads several indexes; the multi-module gate.

**S04, video seam.** `:media:video` api and fake after P48.03 with three additions: roles `MAIN`, `SECOND`, `NEXT`; `sequence()` for
pieces that join; a decoder permit count given as a value. `VideoSlot` beside `ImageSlot` in `:ui:phone`. ExoPlayer behind it.

## 3. Shared types and who freezes them

Publish the type file first, in your first hour, with one test. Users build against it at once.

| Type, package | Owner | Users |
|---|---|---|
| `PhonesTable`, `Device`, hand-over pill `phone.handover`, holder lookup, `studio.script.model.story`, `studio.engine.phone` | S02 | 53, 58, 64, 72, 73 |
| `WatchRule`, `readersOf(thread, pc)`; `Told`, `Held`, `Ledgers`, pill `fact.learned` | S03 | 58, 67, 70, 71, 72 |
| `WallSpec` for two to six feeds, `ClipPlayback`, `ClipRole`, `ClipSequence`, `VideoSlot`, `MomentMark` | S04 | 56, 58, 63, 64, 65 |
| `SealedPack`, `PackSignature`, `BuildMark`, counts over players | S05 | 60, 72, 73 |
| `Gallery`, `PictureFacts` (made, place, edited), `LookEntry` | S06 | 61, 63, 67 |
| `PaperFeature`, `PaperRelief`, `PaperLayers`, `TornEdge` | S07 | 70 |
| `SoundBench`, `SoundMark` (its text is the deaf player's road) | S08 | 65 |
| `Post`, `Story`, `Reel`, `Comment`; `StreamDef`, `StreamPage` after P33 | S09 | 64, 58 |
| Real-time span and every countdown, after P33.04 and P29.11; `CallDef`, `CallState` after P28; `CallScript` | S10 | 63, 65, 70, 71 |
| `FieldTruth`, `Order`, `Outcome` degrees | S11 | 70 |
| `LaneFact`, gaps, clashes, `Chronology` | S12 | 70, 72 |
| `FloorPlan`, `PlanPoint`, `PlaceRef`, `StandingPoint` in `studio.script.model.scene` | S13 | 54, 65, 70 |
| `WrittenPaper`, `WrittenPapers`, `Clauses` table; `SittingView`, `ChainVerdict` | S14 | 61, 67, 72, 73 |
| `CaseFile`, `Threads`, `EndingTable`, `Credits`, `RoadMap` | S15 | 60, 74, 75 |

## 4. Decisions

1. **The world is never saved, and stays so.** 52, 53, 58, 61, 67, 70, 71, 72, 73 are pure projections over the tables, what is
   revealed, flags, settled choices and the journal. New script facts travel as `Op.Sys` pills. No new `Op`, no new `Input`.
2. **Never read ahead.** Every reader takes a `SessionState` or `RevealedWorld`. Flag names, meters, result tags and options not
   chosen never reach the screen, not in the case file and not in the roads not taken.
3. **One clock owner** (S10): an expiry wins an exact tie; foreground time only; `Extended` is three times the time; `Untimed` never
   expires and offers "let it pass". Defaults are title values: one real-time span an episode, 150 seconds.
4. **Hand-over** may set the clock back once for each change of phone, inside the same day, by at most ten hours. Two phones are alive together only where the title says so. A
   title without a phones table is one phone and behaves exactly as today.
5. **A tool is found by feel before it is explained.** Ledgers, lanes and logs live behind papers and messages the player already
   reads. No tables as homework, no meters, no "evidence 3 of 5".
6. **Light on paper (59)** is a 2D relief shader in `:render:fx` with three stills as the equal road, because the 3D seam caps such maps
   at 256 pixels. A folded or torn sheet that turns in the hand uses the 3D host. Same answer in every tier.
7. **Places (68)** get their own limit, 3 MB, in every place the object limit is written. The object limit stays.
8. **Video**: one decoder is the law, two only when the permit says so. Film strips are the default for everything that is not large.
9. **Replay (73)** lives in a second private folder and opens only after the season's end. The first save stays byte for byte the same.
   This replaces ADR-0011 for that one case; write the ADR.
10. **Sealing (57)**: ECDSA P-256 for signatures, AES-256-GCM per episode, only the platform's own crypto. Test keys are made inside
    the test and thrown away. The real key road is written and rehearsed with a throwaway key; the real key is the owner's alone.
    Say plainly in the page what this does not stop.
11. **What the writer sees (57, 72)** is counts over players, never below a group of five, only with the player's yes, no free text off the
    phone without his own tap. Until the owner opens a server account the sink is a file and a local page. Nothing is sent anywhere.
12. **Suspicion** answers stay on the phone; they may enter the counts only by rule 11.
13. **Looks**: the social app, the gallery and the call screen are our own design. S09 keeps a page that shows why each could not be
    mistaken for a real app.
14. **Module names**: the gallery is kind `photos`, package `studio.apps.photos` (the word `gallery` is refused in a release build), and
    the panel never uses the word `playtest`.
15. **ADR numbers**: 3051 to 3075, the number of your phase; a second one gets a letter.
16. **Dependencies**: none new without an ADR and a line to the CTO. Versions move once, in Phase 51, and only on S01's branch until
    the join is measured.

## 5. Files with one owner

| File | Only |
|---|---|
| `Target.kt`, `TargetMatch`, `World*`, `Session*`, `Save*`, `Selectors`, `Attention`, `Revealed*`, `ResolveTool`, `ArgumentView`, `VisibleToolOptions`, `RevealedMessages`, `Problem.kt` | S02 |
| `BindingFile`, `Binder`, `TargetBinding`, `Lowering`, `Direction.kt`, `CheckedSeason`, `TitleWalker`, `ManifestReader`, `StudioTitlePackPlugin`, `:script:cli` | S01 |
| `StoryPhone`, `PhoneInstallation`, `InstalledRoutes`, `AppPlugin`, `SurfacePlugin`, `InstalledSurfaces` in `:ui:phone` | S02, from Phase 52 on |
| `settings.gradle.kts`, `modules.toml`, `build-logic/**`, `config/**`, `app/build.gradle.kts`, `PluginWiring`, `AppGraph`, `docs/seams.*`, `*.api`, `docs/engine-api.md` | S11 |
| `media/**`, `media/video/**` | S04; `studio.media.bench` S08 |
| `render/scene3d/**` | S13; `render/fx/**` S07 |
| `apps/files/**` | S06; its `paper` folder S07 |
| `surfaces/**` | each tool its own package; `surfaces/cross` S14, `surfaces/clock` S12, `surfaces/compare` S07 |

A new table row, a new wiring file, a new lexicon file of your own phase is not a change of somebody else's file.
Never regenerate `*.api`, `seams.sha256` or `engine-api.md` on a crew branch: write "API" beside your `JOIN` and S11 does it once.

## 6. What trips everybody

- Zero findings: 300 lines a file, 40 a function, complexity 10, five parameters, nesting 3, no number without a name, no `!!`, no
  public `Any`, no wildcard import, explicit visibility, warnings are errors.
- `mountCheck`: a file nobody names fails. Wire it in the same pocket or add `path reason` to `config/unmounted-allow.txt` through S11.
- `checkGenericity` reads every word in `src`, tests too, against words from every title. Use dull names in fixtures.
- Pure modules: no `android`, `java.awt`, clocks or `kotlin.random`. `apps` and `surfaces` never see each other: `ComparisonPaper` is the
  pattern for a tool that draws another module's paper.
- A new tool touches five places: `ToolKinds`, its visibility rule, the check that every item is already revealed, the robot's moves, the
  coach. Leave one out and it looks right and plays wrong.
- Each phase has its own small title `titles/_fixtures/p52/` and so on. Never grow `mini`. It is played by the robot in the same pocket
  that adds it.
- Pictures (`SHOT`): 360 dp and tall phone, dark and light, font 1.0 and 1.5. Look at every one before it becomes the reference.

## 7. Seeded from Book 2

Each line: type, pocket, crew, what to do when Book 2's version joins, and why (decision 73). S11 replaces ours or keeps it by this list.

| Type | Pocket | Crew | When both meet | Why |
|---|---|---|---|---|
| `StreamDef` | P63.05 | S09 | keep ours | the compiler counts viewers and reactions; an optional `id`, equal to its block, comes with decision 74 |
| `StreamPlugin`, `StreamPage` | P63.05 | S09 | keep ours | the kind `stream` lives in `:apps:social`, `:apps:stream` is not created |
| `StreamState` | P63.05 | S09 | keep ours | it names the opening line instead of an id |
| `Phrase`, `Details`, `Moment`, `Stretch` | P52.02 | S02 | keep ours | words are compared as they stand (decision 54), Book 2 folds them; its pack minor 2 (`ReadingFormat.kt`, P26.05) goes, ours stays |
| save format 3 | P52.06 | S02 | keep ours | P44.03 writes another format under the same number |
| `SeasonFacts` | P52.14, P72.10 | S02, S15 | keep ours | same four fields as P35.03, but public, written into the save, and it knows the phones |
| `Build`, `Place`, `Row` | P70 | S14 | keep both | ours are internal, in other packages, and mean other things |
| `MediaLimit` | P69.02 | S13 | keep both | `MediaBudget` (P36.16) has the same numbers, but weighs a file in every episode that shows it, ours only where it comes first |
| `CallDef`, `CallRole` | P64.01 | S10 | keep ours | same fields and names; ours stands beside the pack and adds no number to it |
| `CallState` | P64.01 | S10 | keep ours | the same five states, and with them the picture, the clock on the line and whether a ring can be taken |
| `CallLog` | P64.10 | S10 | keep ours | rows with person, way, minute, length and phone; a length alone is a call too, there is no `LengthOnly` |
| `SpeechProfile` | P64.08 | S10 | keep ours | other counting moves every spoken line; there must never be two of this function |
| `RealtimeSpan` | P64.01 | S10 | keep ours | it stands in the direction of the stage; without a cap the evening goes at his own pace, its total 0 means "no clock" |
| `DeadlineState`, `SpanState` | P64.02, P64.03 | S10 | replaced by `TimePolicy.Deadline`, `.Span` | same fields under one public name; ours also says when it ends, for a screen that opens late |
| `TimePolicy` | P64.01 | S10 | keep ours | Standard, Extended, Untimed; its key in the settings is `clockTiming`, as Book 2 has it |
| `Control` | P27.07 | S10 | leave out `CallStart`, `CallAnswer`, `CallEnd` | to take a call or to hang up is no answer in this engine; give the three names no other meaning |

Still open, one line each from the crew: `VideoEngine`, `ClipPlayback`,
`ClipRef`, `PlaybackState`, `FakeVideoEngine` (S04) · `SetOf`, `Nothing`, `RegionAt` (S02) · `script.cli.Step` (S05). As long as a line is missing, ours stays.

## 8. The seven phases that wait for the final story

55, 56, 60, 66, 69, 74, 75. The story is the owner's and is not ours to read, guess or fill. Their machinery is ours, and it is built
now against the practice title and the fixtures: every command, gate, report and test that will run on the day an episode arrives, so
that a final episode goes from folder to phone in one evening. Everything beyond that is `pending-story`, counted honestly.

## 9. A moment in a picture, settled once

Written by S04 for decision 110 from the code at 16840a4f7. File names are unique in the repository, numbers are lines, a name behind "held" is the test. Nothing here is
a wish: what the code does not answer says **open** and names the smallest answer. K1 to K6 stand below: there the code contradicts itself.

| Point | What holds today | Decided in · held by |
|---|---|---|
| 1 event | Has no name of its own. It is the target of an option: `moment` (one frame), `stretch` (two ends), `thing` (a named thing and a frame), `span` (minutes of a wall), `sequence` (cameras). `story.Moment` is another thing: a line of the script. **Open:** the same event in two films. Smallest: one option with one target for each film. Risk: nobody checks that both are the same event | `TimeTargets.kt` 20, 35, 51, `SpanTarget.kt` 16 · held `TargetFormsTest` |
| 2 revision | None in the answer. The pack knows a hash of every file (`AssetRef.hash`) and of itself (`contentHash`). A film is a picture table: a new cut changes `contentHash` and not `structureHash`, so a save goes on, see K1 | `Films.kt` 154, `StructureHash.kt` 28, `UpdatePolicy.kt` 29 · held `WallTableTest` 77, the hash alone |
| 3 viewpoint | The film id; on a wall the camera id. Of two takes the FIRST gives the time of `moment` and `stretch`; both start at the same millisecond. A `thing` may lie in either and carries the frame of its own take | `FilmAnswer.kt` 64 to 73, `FilmArtifact.kt` 92, `TwoTakes.kt` · held `FilmBindingTest.aTimeOfTheSecondTakeAloneIsRefused`, `TwoTakesTest` |
| 4 unit, origin | Film: whole frames, one constant whole rate. **Frame 0 is the first picture**, at 0 ms; frame f stands from `ceil(1000 f / fps)` ms until the next one begins. The writer types seconds: rounded to the ms, then the frame on the screen at that ms (rounded down). The end of the film is its last frame. Wall: ms after `span.starts`, answers in whole minutes. Recording: steps of 20 ms, the same type `Moment` | `FrameClock.kt` 18 to 26, `FilmTargets.kt` 33, `WallClock.kt` 25, 43 · held `FrameClockTest`, `FilmBindingTest.secondsBecomeTheRightFrames` |
| 5 ends | See the next table. Everything counted in frames includes both ends, everything on a wall's line excludes its end | there |
| 6 space | Parts of the picture, 0 to 1 from the upper left, of the small film's width and height. An outline counts as the box around it, for ring, finger and overlap. A finger covers 20 dp to each side; the nearest thing is meant, of two the smaller. Zoom up to 3 changes no answer. **Open:** nobody compares the SHAPE of the large film (only frames and rate). Smallest: refuse it. Risk: none, only the small one is ever installed | `Films.kt` 85, `FilmAnswer.kt` 133 to 157, `FilmHeader.kt` 111, `FilmPlugin.kt` 147 · held `FilmThingTest`, `FilmBoxesTest` |
| 7 turn | The phone is turned: nothing begins anew. Android took the window away: a film comes back with frame, zoom and marks, standing; a wall begins anew (plan in `wip/s04-P56.03-plan.md`). **Open:** a film with a turn written in its head (`tkhd`) is not refused, and every place in it would lie wrong. Smallest: refuse it, `intake.py` writes none. Risk: a file made elsewhere is refused | `FilmPageState.kt` 206, `FilmHeader.kt` 134 · held `FilmReturnTest`; the turn by nothing |
| 8 action | `moment`: "This moment"; the first touch stops the film, that frame is the answer. `stretch`: "From here", "To here", an end behind the other begins anew. `thing`: touch, a ring, "This is my answer". Given by holding 600 ms or by touching twice. A touch on nothing costs nothing. On a wall only a way and a hole: K5 | `FilmAnswer.kt` 81 to 124, 186, `HeldAnswer.kt` 67, `HeavyChoice.kt` 60 · held `FilmAnswerTest`, `HeldAnswerTest` |
| 9 when shown | After the message with the film, or the wall, was revealed; a question whose film has not come opens nothing, and the compiler refuses it. The page learns the form (`Ask`), never the place. A wrong answer already given is not asked for again | `FilmQuery.kt` 38 to 71, `FilmArrival.kt` 36 · held `FilmQueryTest`, `FilmArrivalTest` |
| 10 caption | `heard` is written for everybody from its first frame on, stays, the newest first, no switch. `seen` is spoken by a screen reader from `from` to `to`, of two the first in the file; for the eye P54.22 brings a list. Neither may hold the words of a right option: only `seen` is checked, K6 | `FilmPageState.kt` 129, 137, `FilmBinding.kt` 101 · held `FilmBindingTest.wordsSayWhatIsThereAndNotWhatItProves` |
| 11 stands in | No decoder: the clock runs on, same frame numbers, stills instead: the `still` of a `seen` for all its frames (and one beside it while it stands there), else the last still of the strip at or before the frame. After 1.5 s the page says so. No file at all: the list of options. See K3 | `StageFront.kt` 68, `Films.kt` 38, `FilmPage.kt` 152, `FilmPlugin.kt` 102 · held `StageFrontTest`, `FakeVideoEngineTest`, `FilmPluginTest.aFilmThatCannotBeShownAsksWithItsList` |
| 12 saved decision | `Input.Submit(question, target)` with the frame he gave, also when he took the option from the list. Never the option: K1. A miss is not saved: after a kill the three misses begin again. Half an answer lives in the window's state, not in the save | `Journal.kt` 39, `InteractionView.kt` 289 · held `FilmQueryTest.theThirdMissOpensTheListAndItsLineIsTheAnswer` |
| 13 kept frame | `SavePin(thread, seq, part = Moment or Stretch)`. Another cut shows the picture that has this number now; a number the film no longer has leaves the plain row | `PlayerPins.kt` 59 to 114, `KeptPart.kt` 72 · held `PinPartTest`, `SecondLookSaveTest` |
| 14 receipt | No type of its own. The screen shows what an answer brings only after its save is written: `committedInputs` counts what is on disk. The write begins at once, at most 500 ms after the last one. Killed before: the question is open and nothing was seen. Killed after: the same world. A second answer to a closed question is refused. When the disk fails he plays on from memory and `saveHealth` says so | `SessionPublication.kt` 39, `Autosave.kt` 12, `ApplyChoice.kt` 12 · held `InputDurabilityTest` |

**Ends, exactly.** `w` is what the last number says, else 0.5 s, in frames rounded UP; it counts to both sides. What the player hands in never says how much counts.

| What | Counts | Test |
|---|---|---|
| `moment(yard, t)`, frame m | m - w to m + w, both included | `FilmQueryTest.onlyThePlaceWithinTheToleranceIsRight`, `TargetFormsTest` |
| `stretch(yard, a, b)` | both ends are frames of it; each end for itself within w, both included. Longer or shorter by more is a miss | the same |
| `thing(yard, bag)` | first to last frame of its path, both included; between two places a straight line; one place alone is one frame | the same, `WallTableTest.aThingMovesInAStraightLineAndIsNowhereElse` |
| `seen`, `heard` from, to | both included | `StageFrontTest`; for the words nothing |
| film, dark part and hole on a wall | the first ms is in, the last is out | `WallClockTest` |
| hole as an answer | from rounded down, until rounded up to whole minutes, then both exactly and the wall as its lane. A clock some seconds off still gives it | `WallBindingTest`, `WallFairTest` |

Refused by the compiler: w under half a second; a moment or stretch whose w reaches frame 0 or the last; a stretch under a second; two moments of one question less than 2w + 2 frames apart.

**Where the code contradicts itself**
- **K1, serious.** `targets.md` 43 and `Journal.kt` 28 say a save remembers the option, "which option he took stays true in any case". `Journal.kt` 39 keeps the frame. Cut the film again and the old frame is judged by the new answer: still inside, all stays; outside, the question is open again, the next input fails and the episode starts anew; inside another option, he has silently decided otherwise. `studioc diff` says "Save continues". Smallest: an accepted answer is written as `Choose(question, option)`, one place, S02. Risk: `FilmQueryTest` expects the target; saves made before keep the frame. Until then a new cut keeps its old targets beside the new ones.
- **K2, serious.** `FilmArtifact.kt` 80: an option without a place is a line of the list that three misses open. `InteractionView.kt` 149, 166: one such option puts ALL labels, the right one too, under a button from the first second. Smallest: until the third miss the list holds only the options without a place, S02. Risk: the other tools use the same list.
- **K3, serious.** `FairAnswer.kt` 63 promises every answer on the poorest phone and asks only for one still inside what counts (183). That still may show what was BEFORE the event, and it stands on the screen until the next one: he sees the right picture, gives it, and is wrong. Two stills a second reach half a second too far, films over 48 s more. Smallest: the first still at or after the event must stand wholly inside what counts, or the event has a `seen` with a `still` of its own. Risk: some bound answers need one more picture.
- **K4.** `moment(yard, 12)` is second 12 in `targets` and frame 12 in the `source` of a `[[pin]]` (`PictureSource.kt` 5). And the page prints frame 6 of second 12 as `0:12.06` (`FilmStripBar.kt` 92); a writer who types 12.06 back is up to 0.8 s off at 15 frames a second, more than counts. Smallest: seconds in both, hundredths on the page. Risk: pictures of the page change.
- **K5, known.** `walls.md` 76 lets a wall ask for a moment, a stretch, a thing or a camera; compiler and engine take it, no button gives it. Plan: `wip/s04-P56.03-plan.md`. Until then ask on the film.
- **K6.** `films.md` 73 says the label of a thing gives nothing away; nobody checks it. Smallest: the check of `seen` for labels too. Risk: none.

**The shared scene from this alone.** A film of 12 to 48 s through `intake.py`, or as many drawings with two stills a second: then each whole second is the first frame of a still, which stands half a second, all of it inside
what counts, and K3 cannot bite. Every event begins on a whole second, not the first or the last, with a `seen` from there on; the two pulses at least 2 s apart. Each mark is a `thing` of its own, its path from its first second to its last.

| Way | Build it as | Missing today |
|---|---|---|
| send the frame | option `moment(yard, t)` | nothing |
| pick the mark beside it | option `thing(yard, other)`, a wrong one; may stand in the same question | nothing |
| ask for a second angle | a question of its own before the film's, not an option without a place | K2. Then the second film comes as a message, and the two as `film(yard,gate)` |
| leave without an answer | `resolve = "optional"`: the story goes on, the question stays open and lapses at its closing point | closing the film writes nothing, so no flag says that he left. S02, S03: name the line at which it counts |

# Phase 68 · 3D places: from Blender to a scene the player can turn

**Goal.** A question about a room is answered in the room. The player turns it, steps into it, looks from where a witness stood, and
lays a tape between two corners. The second we build for: *you turn the room and the lie does not fit through the door.*

**After this phase.** A place is made by a script in Blender with one template. One command packs it for three tiers of phone, or says what is
over budget. On the phone it opens from a pin as a small model that can be turned, tilted, entered and flattened into a floor plan with
north and a scale. Things in it open a note, a pin or a paper. Two points give a distance, and the reading can be kept.

**Exit gate** (the plan's PROOF)
1. One command takes the test room from its script to the title folder: `tools/place/place.sh storeroom`. The whole place is under 3,000,000 bytes.
2. The same three questions (touch, stand, measure) are answered in all three tiers and end in equal worlds, compared by world hash.
3. Every name in a place is reached by a screen reader and by the plan, without 3D.
4. DEV: opens under two seconds on a mid-tier phone; ten minutes of turning stay inside heat and memory.

**Reads.** `docs/adr/0010-3d-stack.md`, `docs/bindings.md` ([[model]]), `survey/media-render.md`.

**Stands on.** P24.05 to P24.16 (`Scene3d`, `ProcessEngine`, `ModelPreflight`, `Picker`, `RenderLoop`, `SceneSurface`), P24.17 to P24.20 (`ObjectViewer`,
`ObjectQuestions`, `StillPages`), `Target.Hotspot`, `Target.SetOf` (P26.05, by S02), `EpisodePack.tables` (S02), `[[..]]` tables and asset kinds (S01).

**Gives.** `studio.script.model.scene` (P68.01, frozen). `Places` in `studio.engine.place`. `PlaceScene`, `PlaceViewer`, `PlaceView` in
`studio.render.scene3d.api`. `PlanDrawing` in `studio.ui.phone.plan` for 54, 65 and 70: one drawing of a floor plan for everybody.

## Decisions that hold for every pocket

- **One name, one answer.** A spot, a tape point and a stand are names in one `PlaceRef`. An answer is `Hotspot(place, name)`, a reading is
  `SetOf` of two of them. No answer ever depends on a pixel, an angle or a depth, so no tier can disagree.
- **The tape holds only on named points.** A free reading would be a different number on every phone. Within reach it clicks into the point.
- **Walls are drawn from inside only.** Seen from behind they vanish, and at that moment they stand edge on, so nothing pops. No fading, no
  sorting, no per-frame work, the same on every phone. Only the cut edge on top stays, and it draws the plan.
- **The light is in the picture.** One atlas holds colour and shadow. The model is unlit, so the stills, the rounds and the model are the same picture.
- **House style: a forensic scan.** Clay-grey surfaces, soft light, no people, no brands. Numbered yellow markers beside things (1, 2, 3), lettered discs on
  the floor where one can stand (A, B, C), small blue crosses where the tape holds. Markers are geometry, so all tiers and the plan show the same ones.
- **Coordinates.** Blender: metres, Z up, Y is the top of the drawing. Plan: whole centimetres. glTF: x, up, minus y.
- **Three tiers.** `FULL` the model; `ROUND` one picture strip for the whole turn from each stand; `STILL` one picture from each stand. A tier that
  fails falls to the next and keeps the stand, the question and the selection. Nobody is told that his phone is weak.
- **Budget** for one place, everything together 3,000,000 bytes: 60,000 triangles, 40 draws, 4 materials, one atlas of at most 2048 px (ETC1S or
  UASTC in KTX2), decoded textures 24 MB, rounds 250 KB each, stills 150 KB each. The object limit of 700 KB stays as it is.

---

## P68.01 [U] :script:model: The floor plan and the place that four phases share

Files:
- `script/model/src/main/kotlin/studio/script/model/scene/FloorPlan.kt`, `PlaceRef.kt`
- `script/model/src/test/kotlin/studio/script/model/scene/FloorPlanTest.kt`
- `script/model/src/test/kotlin/studio/script/model/scene/PlaceRefTest.kt`

Whole centimetres, y up, degrees clockwise from the top of the drawing. An opening belongs to a wall. Line of sight goes through windows, gaps and
open doors. `faults()` returns sentences for the person who drew it. Sight and faults stand in files of their own beside the two types.

Done when:
- [JVM] FloorPlanTest, PlaceRefTest: round trip byte for byte, 3-4-5 distance, sight through a hatch and not through a wall, every fault names its part

## P68.02 [U] tools/place: House style, names and the template

Files:
- `tools/place/house.py` (materials, units, helpers: wall with openings, box, marker, stand, tape point)
- `docs/places.md` (the rules for an artist, one page)
- `tools/place/test_house.py`

`house.py` starts an empty Blender scene in metres with a floor and a north arrow, and gives the calls a room is built from. Names carry the meaning:
`level.<id>`, `wall.<id>`, `thing.<id>`, `spot.<id>`, `stand.<id>`, `tape.<id>`, `north`. Whoever models by hand uses the same names;
`python house.py template.blend` writes a file to start from.

Done when:
- [BUILD] test_house: a wall with a door and a window has its openings at the asked centimetres; a wrong name is refused with the rule it breaks; two runs give equal vertices

## P68.03 [S] tools/place: The test room, built by a script

Files:
- `tools/place/rooms/storeroom.py`

Two levels, so that lifting a floor can be seen: a store room 5.2 by 3.8 m with a door, a window and a hatch in the floor above it, and a loft
over half of it. Shelves, a table, a crate that is wider than the hatch, a ladder, a ledger book, a lamp. At least 6 spots, 4 stands, 8 tape points. Three facts for the three
questions: a clean square in the dust (touch), only one stand sees behind the shelf (stand), the crate does not fit through the hatch (measure).

Done when:
- [BUILD] the room builds in under 10 seconds; every rule of P68.02 holds; the three facts are true in the geometry, checked by numbers

## P68.04 [U] tools/place: Light baked once

Files:
- `tools/place/bake.py`

Join each level's still parts into few meshes, unwrap to one atlas, bake colour with soft shadow in Cycles on the CPU (a sky dome, the lamps, contact shadow),
dilate the seams, write one sRGB atlas. Walls face inward only.

Done when:
- [BUILD] no visible seam at 1:1 in a contact sheet; bake under 4 minutes on 4 cores at 1024 px; the atlas is used above 60 percent; two bakes differ by less than 1 percent

## P68.05 [U] tools/place: The plan comes out of the model

Files:
- `tools/place/plan.py`, `tools/place/test_plan.py`
- `sim/src/test/kotlin/studio/sim/StoreroomTest.kt`

Read walls, openings, things and named points out of the scene and write `<id>.json` in the exact shape of `PlaceRef` without labels. The drawing can never disagree
with the model because nobody draws it.

Done when:
- [BUILD] test_plan: walls, doors and distances of the store room equal the numbers in its script to the centimetre
- [JVM] the JSON decodes as `PlaceRef` and has no faults except the missing labels

## P68.06 [U] tools/place: Stills and rounds that know what is in them

Files:
- `tools/place/pictures.py`

From each stand one still (3:4, 1080 px wide, 75 degrees high) and one round strip (whole turn, 2880 by 800, its middle at the stand's facing), rendered from the baked atlas.
The camera stands level and its frame is shifted down: the horizon lies one third from the top, in still, round and viewer alike, because what matters in a room lies low.
For every name an index pass finds the pixels that are really visible, and writes them as a region, grown to at least 13 percent of the width so that a finger finds it.
Hidden things get no region.

Done when:
- [BUILD] every spot and tape point is in at least one still; a thing behind the shelf is in none from the door; regions of two spots overlap by less than a third
- [SHOT] contact sheet of all stills and rounds, looked at

## P68.07 [U] tools/place: One command, and the checker that says no

Files:
- `tools/place/place.sh`, `tools/place/check_place.py`, `tools/place/budget.json`, `tools/place/test_check.py`

`place.sh <room> <title folder>` runs build, bake, plan, pictures, KTX2, meshopt and the check, and copies the result only when the check passes. The checker names what is over
which limit, for each tier, and what to do about it.

Done when:
- [BUILD] the store room arrives under 3,000,000 bytes in all; one break of each kind (triangles, texture side, draws, unknown name, thing in no still, bytes) is refused by its own sentence
- [BUILD] gltf-validator: no error

## P68.08 [U] tools/place: Seen through the renderer the app ships

Files:
- `tools/place/look/look.mjs`, `tools/place/look/index.html`

Filament's own web build, same version as the app, in a headless browser. Loads the shipped GLB, sets the camera from a pose file and saves pictures. Used by us and by an artist; never part of the app.

Done when:
- [SHOT] the store room from every stand differs from its still by less than 4 percent mean; from outside, near walls are gone and far walls stand
- [BUILD] a table of draws, triangles and load time from the renderer's own counters

## P68.09 [S] :script:model: Places in the pack

Files:
- `script/model/src/main/kotlin/studio/script/model/story/PlacesTable.kt`
- `script/model/src/test/kotlin/studio/script/model/story/PlacesTableTest.kt`

Typed readers for the tables `plans` and `places`. A broken entry is dropped and named, it never throws.

Contract:
```kotlin
public fun EpisodePack.plans(): Map<String, FloorPlan>
public fun EpisodePack.places(): Map<AssetId, PlaceRef>
```

Done when:
- [JVM] round trip; a pack without tables keeps its bytes; one broken place among three leaves two and one problem

## P68.10 [U] :script:compiler: A place is written in the bind file

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/PlaceBinding.kt`, `docs/bindings/places.md`
- `script/compiler/src/test/kotlin/studio/script/compiler/PlaceBindingTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PlaceRulesTest.kt`

```toml
[[place]]
pin = "P05"
id = "storeroom"
label = "The store room"
[[place.names]]
id = "crate"
label = "Crate"
note = "Nailed shut"      # or opens = "pin(P07)", "file(stock-list)", or neither
```
`[[plan]]` binds a drawing without a model for phases 54, 65 and 70. Coordinates come from `assets/place/<id>.json`; the writer only names things. Every name needs a label, because a screen reader speaks it.

Done when:
- [JVM] the store room binds; a missing label, an unknown name, an unknown pin, a place without its stills each give one problem with line number and the way out

## P68.11 [S] :script:compiler: The budget at the door of the pack

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/assets/PlaceBudget.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PlaceBudgetTest.kt`

The compiler measures the shipped GLB itself (bytes, triangles, draws, materials, textures, extensions, node names) with `GlbInspector` against the same numbers as `budget.json`.

Done when:
- [JVM] the store room passes; the object limit is unchanged; budget.json and the Kotlin limits are compared by the test

## P68.12 [U] :engine: What a place may show and what it answers

Files:
- `engine/src/main/kotlin/studio/engine/place/Places.kt`
- `engine/src/test/kotlin/studio/engine/place/PlacesTest.kt`

Pure projections of a `SessionState`. A place exists for the player when he holds its pin. A spot that opens a pin he does not hold opens nothing and says only its label.
The form of a question follows from what can be answered (touch, stand, tape) and tells nothing about which answer is right.

Contract:
```kotlin
public object Places {
    public enum class Ask { TOUCH, STAND, TAPE }
    public data class Question(val interaction: Int, val ask: Ask)
    public data class Reading(val from: String, val to: String, val centimetres: Int)
    public fun held(state: SessionState): List<PlaceRef>
    public fun question(state: SessionState, place: PlaceRef): Question?
    public fun opens(state: SessionState, place: PlaceRef, spot: String): SpotOpens?
    public fun reading(place: PlaceRef, first: String, second: String): Reading?
    public fun answer(place: PlaceRef, ask: Ask, names: List<String>): Target?
}
```

Done when:
- [JVM] PlacesTest: nothing before the pin; a spot's pin opens only when held; a reading is equal in both orders; the same names give equal targets

## P68.13 [U] titles/_fixtures/p68: A small story about a room

Files:
- `titles/_fixtures/p68/**`, `sim/src/test/kotlin/studio/sim/PlaceStoryTest.kt`

A few messages, one pin with the store room, the three questions of the exit gate, one wrong answer that costs something and one road on. Played by the robot.

Done when:
- [SIM] every road ends; level 0 without bindings ends too; the robot answers the three questions right and wrong

## P68.14 [U] :sim: Three tiers, one world

Files:
- `sim/src/test/kotlin/studio/sim/PlaceTiersTest.kt`

What a finger gives in each tier (a hold picked in the model, a region touched in a round, a region touched in a still) goes through the same function to a target. All 27 combinations of tier and question end in the same world hash.

Done when:
- [SIM] 27 equal hashes, right and wrong answers; a region id that is not a name of the place is refused in every tier

## P68.15 [U] :render:scene3d: The seam for places, and its fake

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/api/PlaceViewer.kt`, `fake/FakePlace.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/FakePlaceTest.kt`

Contract:
```kotlin
public data class ScenePoint(val x: Double, val y: Double, val z: Double)            // metres, y up
public data class PlaceStand(val id: String, val eye: ScenePoint, val facing: Double)
public data class PlaceHold(val id: String, val at: ScenePoint, val reach: Double)
public data class PlaceLevel(val id: String, val base: Double, val height: Double)
public data class PlaceScene(val asset: AssetId, val size: ScenePoint, val levels: List<PlaceLevel>, val stands: List<PlaceStand>, val holds: List<PlaceHold>)

public sealed interface PlaceView { data object Outside; data class Inside(val stand: String); data class Above(val level: String) }

public interface PlaceViewer : AutoCloseable {
    public val state: StateFlow<ViewerState>
    public val view: StateFlow<PlaceView>
    public fun go(view: PlaceView)
    public fun turn(dx: Float, dy: Float)
    public fun zoom(factor: Float)
    public fun level(id: String)          // this level and those under it
    public fun tape(shown: Boolean)       // the small blue crosses
    public suspend fun pick(x: Float, y: Float): String?
    // attach, detach, visible, release, reset, reduceMotion, allowance and close as in Viewer3d
}
public fun Scene3d.openPlace(place: PlaceScene): PlaceViewer
```

Done when:
- [JVM] FakePlaceTest: every call after close does nothing; a pick returns the hold in front; failing keeps the last view

## P68.16 [U] :render:scene3d: A camera on rails

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/camera/PlaceCamera.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/PlaceCameraTest.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/PlaceStepsTest.kt`

Outside: turning around the middle, never under the floor, the place never leaves the picture. Inside: feet stay on the stand, the head turns all round and 50 degrees up and down; the wall follows the finger. Pinching in from outside steps to
the nearest stand in the middle of the picture, pinching out steps back outside. Above: straight down, then the drawn plan takes over. Moves take 450 ms along one curve; a finger turns the head at once and the step still finishes, so nobody hangs between two places. Pinching in keeps
the heading the player had; choosing a stand lands on its still. Reduced motion cuts. At rest nothing is drawn.

Done when:
- [JVM] PlaceCameraTest: 10,000 random gestures keep the middle in the picture and the eye above the floor; at a stand the camera equals the still's; a finger moved by one picture width turns by the picture's angle; settles to rest

## P68.17 [U] :render:scene3d: The place in Filament

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativePlace.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/PlacePreflightTest.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/PlaceLevelsTest.kt`
- `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/PlaceLifecycleTest.kt`

Own limits, no studio light, no ground plate, colours unchanged (linear tone mapping), levels hidden by node, one draw per level and material. Opening an object from a place closes the place first and comes back to the same stand and angle: one live viewer is the law.

Done when:
- [JVM] PlacePreflightTest: store room passes, an object at 700,001 bytes still fails as an object; levels map to nodes; all handles are returned after close
- [DEV] first frame under two seconds on a mid-tier phone; ten minutes of turning

## P68.18 [U] :surfaces: One place, three tiers

Files:
- `surfaces/src/main/kotlin/studio/surfaces/place/PlaceSession.kt`, `PlaceTier.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/PlaceSessionTest.kt`

The state of an open place: tier, stand, level, plan or room, question, selection, tape. Chooses the tier once, falls on failure, keeps everything else. Saved and restored.

Done when:
- [JVM] PlaceSessionTest: a failure in the middle of a reading keeps the first point; restoring after process death gives the same stand and selection; a tier never rises under a player who is looking

## P68.19 [U] :ui:phone: The drawing of a floor plan

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanDrawing.kt`, `PlanLayout.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PlanLayoutTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PlanShotsTest.kt`

Walls, openings, outlines, markers, stands, north and a scale of a round length, drawn once and cached. Touch gives the nearest name within 24 dp. Used by 54, 65 and 70 with their own marks on top.

Done when:
- [JVM] PlanLayoutTest: centimetres to pixels and back within one centimetre; the scale is a 1, 2 or 5 step between a fifth and a half of the width; labels never overlap
- [JVM] over the plan the stand he came from is marked, and the description says it (G51); on another floor nothing is marked
- [SHOT] the store room, dark and light, 360 dp and tall, font 1.0 and 1.5

## P68.20 [U] :surfaces: Rounds and stills

Files:
- `surfaces/src/main/kotlin/studio/surfaces/place/RoundView.kt`
- `surfaces/src/test/kotlin/studio/surfaces/RoundMathTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/PlaceScreenTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/PlaceScreenShotsTest.kt`

The round strip follows the finger sideways without an end. Stills change by the stand. Both draw the same marks and take the same touches as the model.
PlaceScenesTest, PlacePicturesTest and RoundShotsTest belong here too: the regions of the store room, the camera of the pictures, and how both look.

Done when:
- [JVM] RoundMathTest: a region across the seam is hit from both sides; the opening angle equals the still's; one full turn returns to the same pixel
- [SHOT] both, with a selection and with the tape

## P68.21 [U] :surfaces: The tape

Files:
- `surfaces/src/main/kotlin/studio/surfaces/place/Tape.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/TapeTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/CarriedLengthTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/PlaceAnswerTest.kt`

First touch holds, second touch reads, a third starts again. The line and the number stand in the picture and on the plan. "Keep" makes a pin of the player's own with the two labels and the number. A kept reading can be carried: laid on a second pair of points,
the old length lies over the new one to scale, in the picture and on the plan, and stands out at the end by the centimetres that are too many; the
screen reader says both lengths and what is left over. A touch with no point near says so by a small shake and one word, not by a guess.

Done when:
- [JVM] TapePinsTest in `:engine`: a kept reading is the same from whichever end, also after a save and a load; a foreign name is no reading
- [JVM] CarriedLengthTest: the crate over the hatch stands out by the difference, in the direction of the second pair, from whichever end; a shorter one leaves a gap
- [JVM] TapeTest: the same reading in three tiers and on the plan; keeping, listing and removing; a kept reading survives a save and a load and costs under 60 bytes

## P68.22 [U] :surfaces: Without eyes, without hands, without sound

Files:
- `surfaces/src/main/kotlin/studio/surfaces/place/PlaceA11y.kt`, the lexicon file of this phase
- `script/model/src/test/kotlin/studio/script/model/scene/SurroundingsTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/place/PlaceA11yTest.kt`

A screen reader gets the place as a list: where you stand, what is around you by direction ("left, near: 3, Crate"), where you can go. Every gesture has a button. The three languages.

Done when:
- [JVM] PlaceA11yTest: every name is reachable and spoken once; directions are right from all four stands; the three questions are answered by the list alone; all keys in three languages

## P68.23 [S] :app: A pin opens its place

Files:
- `app/src/main/kotlin/studio/app/book3/P68Wiring.kt`, `apps/evidence` one slot
- `app/src/test/kotlin/studio/app/book3/PlaceDoorTest.kt`

Done when:
- [JVM] the pin of the fixture opens the place, a pin with a model still opens the object, a title without places installs nothing

## P68.24 [U] The player's walk

Somebody who did not build it goes through the fixture from the first message to the last in each tier, writes down every second in which he was lost, and we mend those.

Done when:
- [SHOT] the walk as one sheet, in three tiers; [JVM] the walk as a test through the real screens; [DEV] the same on a phone

## P68.25 [S] The gate and the report

Done when:
- [BUILD] everything that this phase touched, once; [DOC] `phase-68-report.md`, one page with measured numbers and what is open

# Phase 24: 3D core: Filament and the object viewer

**Goal.** Some evidence is a thing, not a picture: a panel with one bright screw, a bottle cap, a key. Give the studio a real-time 3D renderer that lets the player turn such an object in their hands under believable light and touch the part that matters, without paying for it in download size, memory, heat or frames, and without any title ever depending on 3D being available.

**After this phase.** A pin whose binding names a model opens in an object viewer: physically based materials, image-based light, a soft shadow, orbit, pinch zoom, inertia, and parts that can be touched as answers. The renderer draws only when something changes. On a device that cannot or should not run it, the same pin opens as stills with the same answerable regions. The app's native libraries are measured, aligned for 16 KB pages and within the size budget.

**Exit gate**

- Camera, hotspot and model-inspection logic pass on the JVM with no native library loaded
- The fault matrix (no GLES 3, engine failure, bad model, surface lost, low memory) ends in the stills viewer every time with zero crashes (JVM with fakes)
- The mini fixture model renders, orbits and picks correctly on a phone or a GLES 3 emulator (pending-device)
- Idle viewer draws zero frames over 3 seconds (counter; confirmed on device)
- Native libraries pass the 16 KB check and the 3D stack adds at most 6.5 MB to the arm64 download (BUILD, measured)
- Viewer open-to-first-frame and orbit frame timing within budget on both device classes (pending-device)

**Owner.** No real 3D model exists yet and code cannot make a good one. This phase builds the viewer and proves it with a small test object. Which pins deserve a model is a creative and budget decision: the phase ends with a list of candidates and what each would cost in megabytes, for you to choose from and commission.

**Reads.** Part 5 (stack), Part 6 (budgets: memory with 3D, 3D stack size), docs/assets.md, Law 3, Law 5, Law 6, Law 8

## P24.01 [U] docs: What 3D is for here, and the decision

Depends on: P23.25

Files:
- `docs/adr/0010-3d-stack.md`
- `docs/3d.md`

Record the decisions before any code. Renderer: Filament, OpenGL ES 3.0 backend (the widest device coverage at this API floor), prebuilt ubershader materials (no material compiler in the app). Role: inspect single objects in Book 1; places and staged scenes come later on the same host. Rules: every model ships with stills, so 3D is an upgrade and never the only way to see or answer something; the renderer draws on demand; nothing outside `:render:scene3d` imports a Filament type; the module is kept free of dependencies on apps so it can become an on-demand download later without redesign. Write `docs/3d.md`: one page for artists on what a model must be (units in metres, Y up, one object, named hotspot nodes, budgets).

Done when:
- [DOC] ADR-0010 and `docs/3d.md` exist; the ADR lists the three alternatives considered (no 3D, pre-rendered turntables, a game engine) and why each lost

## P24.02 [U] :render:scene3d: The seam: a 3D contract with no renderer in it

Depends on: P24.01, P13.04

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Viewer3d.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/api/ModelRef.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/fake/FakeScene3d.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/FakeScene3dTest.kt`

Define what the rest of the app may know. `Scene3d` reports `Availability` (ready, unavailable with a reason, not yet probed) and opens a `Viewer3d` for a `ModelRef` (asset id, rig id, camera limits, hotspots). `Viewer3d` exposes a state flow (loading with progress, showing, failed), accepts a drawing surface, takes orbit, zoom, pan and reset commands, answers `pick(x, y)` with a region id or nothing, and closes. No Filament class appears in these signatures. `FakeScene3d` implements the contract with pure Kotlin (it tracks camera pose and answers picks from the hotspot list), so every screen and test outside this module runs on the JVM.

Contract:
```kotlin
interface Scene3d { val availability: StateFlow<Availability>; fun open(model: ModelRef): Viewer3d } ; interface Viewer3d { val state: StateFlow<ViewerState>; fun attach(surface: Surface, width: Int, height: Int); fun detach(); fun orbit(dx: Float, dy: Float); fun zoom(factor: Float); fun reset(); suspend fun pick(x: Float, y: Float): RegionId?; fun close() }
```

Done when:
- [JVM] FakeScene3dTest: open, attach, orbit, pick a declared hotspot, close; `pick` outside every hotspot returns null; the API dump of the `api` package contains no `com.google.android.filament` type

## P24.03 [U] :render:scene3d: Starting and stopping the engine

Depends on: P24.02

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/EngineHolder.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Probe.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/EngineHolderTest.kt`

One Filament `Engine` per process, created on the first open and never at app start. Before creating it, probe: OpenGL ES version from the activity manager (3.0 or higher required), device tier (Floor is unavailable by policy unless a title overrides), and the governor's allowance. Creation runs on the main thread inside a guard: any exception or native load failure sets availability to unavailable with the reason and is never retried in the same process. Teardown destroys in the documented order (views, scenes, assets, renderer, swap chain, engine) and is idempotent. The engine is released when the title closes, on a trim-memory signal while no viewer is open, and after 60 seconds with no viewer.

Done when:
- [JVM] EngineHolderTest through a thin native facade and its fake: probe outcomes for five device descriptions; a thrown load error yields unavailable once and no second attempt; teardown order; idle release after 60 seconds in virtual time

## P24.04 [U] :render:scene3d: A surface inside Compose

Depends on: P24.03

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SwapChainOwner.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/SwapChainOwnerTest.kt`

Host the renderer in Compose with the texture-backed embedded external surface, so the 3D view clips to rounded corners, fades and moves like any other content during transitions (the cost, one extra composition of the texture, is accepted for a viewer and is measured in P24.24). When the surface is created, create the swap chain; on resize, update the viewport and camera projection; when it is destroyed, destroy the swap chain and flush before returning. The surface is opaque, sized to the layout in physical pixels times a render scale from the quality table, and never larger than 1440 pixels on its long side.

Done when:
- [JVM] SwapChainOwnerTest with the fake facade: create, resize twice, destroy leaves no swap chain; a destroy during a pending frame flushes first; the render size is capped

## P24.05 [U] :render:scene3d: Drawing only when something changed

Depends on: P24.04

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/host/RenderLoop.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/RenderLoopTest.kt`

A 3D view that redraws a still object sixty times a second is the easiest way to heat a phone. The loop renders a frame only when the scene is dirty: the camera moved, an animation or inertia is running, a texture finished loading, the surface changed, or tension or quality settings changed. It registers a frame callback only while dirty and unregisters when a frame leaves nothing pending. When the view is not visible (another screen, a sheet fully covering it, the app paused) nothing is drawn whatever is pending. Expose a frame counter for tests and the debug overlay.

Done when:
- [JVM] RenderLoopTest with a fake frame clock: an orbit of 10 moves draws at most 10 frames plus inertia frames and then stops; 3 idle seconds draw zero frames; invisible plus dirty draws zero

## P24.06 [S] :script:compiler: Reading a model file without a renderer

Depends on: P24.01, P06.10

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbInspector.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/GlbInspectorTest.kt`

Models arrive as binary glTF. Parse the container in pure Kotlin (the header, the JSON chunk, the sizes of the binary chunk) and report: triangle count from index accessors, vertex count, number of materials, textures with their pixel sizes and formats, the extensions used and required, node names, the bounding box from position accessor bounds, and whether animations or skins are present. Nothing is decoded beyond what the JSON states. This lets the compiler enforce budgets and lets tests reason about models with no native code.

Done when:
- [JVM] GlbInspectorTest: the fixture model reports its known triangle and node counts and bounds; a truncated file and a wrong magic number are `ASSET_MODEL_INVALID` with the byte offset; a file requiring an unsupported extension reports it by name

## P24.07 [U] :script:compiler: Binding a model

Depends on: P24.06, P06.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ModelBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ModelBindingTest.kt`
- `docs/bindings.md`

A `[[model]]` block attaches a model to a pin: the asset, a light rig id, the opening camera (yaw, pitch, distance as a multiple of the object's radius) and its limits, an optional slow idle turn, the hotspots (node name, region id, radius in millimetres, `altLabel`), and the stills that stand in for it (at least two images, with the same region ids declared as 2D regions). Validation: the file passes its budgets (at most 30,000 triangles, 3 materials, textures up to 1024 pixels, 700 KB on disk); every hotspot node exists in the file; every hotspot region id also exists on at least one still; only supported extensions are required. A model without stills is an error in every build, because the stills are the guarantee that the pin works everywhere.

Done when:
- [JVM] ModelBindingTest: the mini fixture binds with two hotspots and two stills; a hotspot naming a missing node is `BIND_MODEL_NODE_MISSING`; a model with no stills is `BIND_MODEL_NO_STILLS`; a 45,000-triangle file is `ASSET_MODEL_BUDGET`

## P24.08 [S] tools: Preparing models, and a test object

Depends on: P24.07

Files:
- `tools/assets/model.sh`
- `tools/assets/make_fixture_model.py`
- `titles/_fixtures/mini/assets/models/README.md`
- `docs/3d.md`

Two tools. `model.sh` takes an artist's export and produces a shippable file: geometry compressed with meshopt, textures resized to budget and encoded to KTX2, unused data removed, using freely available command-line tools named with their versions in `docs/3d.md`; it prints the inspector's report before and after. `make_fixture_model.py` writes, with no dependencies beyond the Python standard library, a small original test object for the mini title: a box of 12 triangles with differently coloured faces and two named hotspot nodes on opposite faces, so orientation and picking can be checked by eye and by test. Commit the fixture and its two stills.

Done when:
- [SIM] the fixture generator is deterministic (same bytes on two runs) and its output passes `GlbInspector` with 12 triangles and 2 hotspot nodes
- [DOC] `docs/3d.md` names the tools and the commands

## P24.09 [U] :render:scene3d: Loading a model

Depends on: P24.03, P24.06

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelLoader.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/ModelLoaderTest.kt`

Load a model from the pack in stages that never block a frame. Read the bytes on the IO dispatcher. Create the asset with the glTF loader and the ubershader material provider on the main thread (Filament objects belong to one thread). Load resources asynchronously and pump the loader a little each frame until done, reporting progress. Add renderables to the scene only when complete, then compute the bounding sphere, frame the camera and mark the scene dirty. Closing the viewer at any stage cancels cleanly and destroys what was created. One model is loaded at a time; a second request while one is loading waits for the first to be cancelled.

Done when:
- [JVM] ModelLoaderTest with the fake facade and virtual time: stage order; progress is monotonic; cancel at each of four stages leaves zero live objects; a loader error yields `Failed` with the asset id

## P24.10 [S] :render:scene3d: Textures that stay small

Depends on: P24.09

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/TextureChoiceTest.kt`

Compressed textures keep both the download and GPU memory small. At engine start, record which compressed formats the device supports. KTX2 textures are transcoded on load to ASTC where available, otherwise ETC2; an uncompressed fallback is allowed only for textures of 256 pixels or less. Mipmaps come from the file. Anisotropic filtering is capped at 4 on the Reference tier and off elsewhere. Account every texture's GPU bytes in a per-viewer total and refuse to load a model whose textures would exceed 48 MB, reporting it as a failure that falls back to stills.

Done when:
- [JVM] TextureChoiceTest: format choice for three capability sets; the byte accounting for a 1024 square ASTC and ETC2 texture with mips; a model over the cap is refused

## P24.11 [S] :render:scene3d: Light rigs

Depends on: P24.09

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/LightRig.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/LightRigTest.kt`

An object looks real when its light does. A rig is data: an image-based light (a small prefiltered environment), its intensity and rotation, one directional key light with a soft shadow onto an invisible ground plane, exposure, and a background colour or gradient from the title's tokens (no visible skybox: the object floats in the phone's own interface). Ship three studio rigs: `desk` (warm, one side), `office` (flat, cool, overhead) and `night` (dim, single hard source). A title may add rigs. Tone mapping is filmic. The rig's key light direction is fixed to the camera's frame by default so that turning the object lets light rake across its surface, which is what reveals scratches and tool marks.

Done when:
- [JVM] LightRigTest: the three rigs parse and resolve; a camera-relative key light direction is recomputed for four camera yaws; an unknown rig id falls back to `desk` with one warning

## P24.12 [S] tools: Making light rigs

Depends on: P24.11

Files:
- `tools/assets/make_rig.sh`
- `render/scene3d/src/main/assets/rigs/README.md`
- `docs/3d.md`

Environments are generated, not hand-made: `make_rig.sh` runs Filament's environment tool on a source panorama and writes the prefiltered light at a small size. Budget: each rig at most 350 KB, three rigs at most 1 MB together. Source panoramas must be the studio's own renders or carry a licence that allows redistribution without attribution requirements the app cannot meet; record each source, its author and its licence in the README beside the files. If no suitable source is available when this pocket is worked, generate three simple procedural environments (gradient sky with one or two bright rectangles) with the tool and say so in the report.

Done when:
- [SIM] three rig files exist within budget and the README lists a source and licence for each
- [DOC] the command is in `docs/3d.md`

## P24.13 [U] :render:scene3d: The orbit camera

Depends on: P24.02

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/camera/OrbitCamera.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/OrbitCameraTest.kt`

Pure mathematics, no renderer. State: target point, yaw, pitch, distance. Orbit by screen deltas scaled so that a drag across the view turns the object about 180 degrees; pitch clamped (default minus 10 to 80 degrees) so the camera cannot go under the ground; distance clamped between the limits of the binding; zoom multiplies distance about the target. Inertia: on release the angular velocity decays exponentially (time constant 280 ms) and stops below a threshold. `frame(boundingSphere, fov, aspect)` sets the distance so the object fills 70 percent of the shorter side. `reset()` animates to the opening pose over the `settle` spring. Output is an eye, target and up vector and the projection's near and far planes fitted to the object.

Done when:
- [JVM] OrbitCameraTest: clamps at all four limits; a full-width drag turns 180 degrees within 1 percent; inertia stops within 1.5 seconds; framing a unit sphere at three aspect ratios leaves it at 70 percent of the shorter side

## P24.14 [S] :render:scene3d: Hands on the object

Depends on: P24.13, P24.05

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/host/ViewerGestures.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/ViewerGesturesTest.kt`

One finger orbits; two fingers pinch to zoom; double tap resets; a tap that did not move is a pick. Gestures are processed on the pointer input path and write camera state directly, marking the scene dirty, with no recomposition. The view claims horizontal drags that start inside it so the system back gesture at the screen edge still works (a 24 dp edge strip is left alone), and a vertical drag starting in the top 15 percent is left to the sheet that hosts the viewer. Under reduce motion, inertia and the idle turn are off.

Done when:
- [JVM] ViewerGesturesTest: drag, pinch, double tap and tap map to the four camera calls; a drag starting in the edge strip is not consumed; sixty drag events cause zero recompositions

## P24.15 [U] :render:scene3d: Touching a part

Depends on: P24.13, P24.09

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/pick/HotspotMath.kt`
- `render/scene3d/src/main/kotlin/studio/render/scene3d/pick/Picker.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/HotspotMathTest.kt`

A hotspot is a named node on the object's surface with a radius. On a tap, ask the renderer for the surface point under the finger (one asynchronous pick that resolves on the next frame), convert it to the model's space, and return the hotspot whose centre is within its radius of that point; if several qualify, the smallest radius wins; if the tap hit no surface or no hotspot, return nothing. Because the test uses the visible surface point, a hotspot on the far side of the object cannot be hit through it. Hotspots are never drawn. The mathematics lives in `HotspotMath` as pure functions; `Picker` adapts the renderer's pick result.

Done when:
- [JVM] HotspotMathTest: hits at the centre, at the edge and just outside the radius; overlapping hotspots resolve to the smaller; a point on the opposite face misses; scale and rotation of the model do not change results

## P24.16 [S] :render:scene3d: Quality by tier

Depends on: P24.05, P23.20

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Quality.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/QualityTest.kt`

One table decides what the renderer spends. Mid tier: render scale 0.85, fast approximate anti-aliasing, no ambient occlusion, no bloom, shadows at 1024. Reference tier: render scale 1.0, four-sample multisampling, ambient occlusion on, a faint bloom, shadows at 2048. Dynamic resolution is on for both with a floor of 0.6. The governor's allowance removes, in order: the idle turn, ambient occlusion and bloom, multisampling, then lowers render scale to 0.7. While the camera is moving, the Mid tier drops ambient-occlusion-class effects entirely and restores them 200 ms after motion ends, because nobody inspects fine shading during a swipe.

Done when:
- [JVM] QualityTest: settings for each tier at each allowance; the moving and resting sets; a change marks the scene dirty exactly once

## P24.17 [U] :apps:evidence: The object viewer

Depends on: P24.02, P24.14, P20.07

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt`
- `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewerState.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt`

Fill the "View in 3D" slot of the pin detail. Opening: the pin's first still expands from its thumbnail to the viewer frame and stays visible while the model loads behind it; when the model's first frame is ready at the same camera pose as the still was taken from, the still cross-fades away over 180 ms, so the player never sees a spinner or an empty box. The screen shows the object on the rig's background, the pin's title, a reset control and "Stills". A tap on a part while a question that accepts hotspots is open raises the answer bar; otherwise a tap does nothing visible. Closing reverses the transition onto the still. The screen depends on `Scene3d` only and is tested with the fake.

Done when:
- [JVM] ObjectViewerTest with `FakeScene3d`: the still stays until the first-frame signal; a pick with a question open raises the answer bar and confirming submits `hotspot(asset, region)`; with no question open nothing is submitted
- [SHOT] `ObjectViewerShots`: loading over the still; showing (fake frame); answer bar raised

## P24.18 [U] :apps:evidence: The same object, without 3D

Depends on: P24.17, P19.07

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/object/StillsViewer.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/StillsViewerTest.kt`

When 3D is unavailable, refused by policy or failed, and whenever the player chooses "Stills", the pin opens as its stills in the photo viewer: swipe between views, pinch to zoom, and the 2D regions declared for the same region ids are answerable in exactly the way the hotspots are. The choice between object and stills is made when the viewer opens, from availability, tier, governor allowance and the player's setting "3D objects: on or off", and is never changed underneath the player while they are looking. Nothing on screen apologises for the absence of 3D.

Done when:
- [JVM] StillsViewerTest: with `Scene3d` unavailable the pin opens in stills and a region tap submits the same `hotspot` target as the 3D path; the setting off forces stills on a Reference device

## P24.19 [S] :render:scene3d: Memory and release

Depends on: P24.09, P24.10, P24.03

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Accounting.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/AccountingTest.kt`

Count what is alive: assets, textures, materials instances, entities, GPU texture bytes. Closing a viewer must return every count to its value before opening; the engine's idle release must return all counts to zero. A trim-memory signal at the "running low" level closes nothing the player is looking at but drops the cached rig textures of rigs not in use; at "critical" the viewer switches to stills at the next safe point and releases the engine. Budget with one model open: at most 80 MB of native and GPU memory added over the 2D app, measured on device.

Done when:
- [JVM] AccountingTest with the fake facade: fifty open and close cycles end with the starting counts; idle release reaches zero; the two trim levels behave as stated

## P24.20 [U] :render:scene3d: When 3D fails

Depends on: P24.03, P24.09, P24.18

Files:
- `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Faults.kt`
- `render/scene3d/src/test/kotlin/studio/render/scene3d/FaultMatrixTest.kt`

Every way this can go wrong ends the same way: the player sees the stills, and the log has one line. Cases: OpenGL ES below 3.0; native library fails to load; engine creation throws; the surface is lost and not recreated within 2 seconds; the model file is invalid; a required extension is unsupported; textures exceed the cap; the resource loader reports an error; the first frame does not arrive within 4 seconds. After any engine-level failure 3D is unavailable for the rest of the process. No case may throw into Compose or leave a surface attached to a dead engine.

Done when:
- [JVM] FaultMatrixTest: nine cases through the fake facade each end with `ViewerState.Failed`, a stills fallback signal and exactly one log line; zero uncaught exceptions; counts return to baseline

## P24.21 [U] :app: Native code, measured

Depends on: P24.03, P01.24, P13.22

Files:
- `app/build.gradle.kts`
- `build-logic/src/main/kotlin/studio/build/NativeReport.kt`
- `docs/size.md`

The app now carries native libraries for the first time. Ship only `arm64-v8a` and `armeabi-v7a` in release (x86_64 in debug for emulators). Run the 16 KB check of P01.24 on every packaged library and fail the build if any is not aligned; if a Filament artifact fails it, stop and write a blocker with the library name and the check's output instead of working around it. Extend the size report: download size per ABI before and after the 3D stack, each native library's compressed size, rig assets, and the total against the 6.5 MB budget. Keep rules for Filament's JNI entry points go in the module's consumer rules.

Done when:
- [BUILD] `nativeReport` runs on the release bundle and prints per-ABI sizes; the 16 KB check passes for every library or a blocker file exists naming the one that does not
- [DOC] `docs/size.md` holds the measured figures and the remaining headroom

## P24.22 [S] :apps:evidence: An object for screen readers

Depends on: P24.17, P24.18

Files:
- `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectA11y.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectA11yTest.kt`

The viewer announces the pin's title and the model's alt text. It offers actions "turn left", "turn right", "tilt up", "tilt down", "closer", "farther" and "reset", each moving the camera by a fixed step, and a list "Parts you can choose" built from hotspot `altLabel`s plus "somewhere else", which is how a part is touched without sight; the list is the same whether the object or the stills are showing and never says which part is right. With a screen reader active the idle turn is off.

Done when:
- [JVM] ObjectA11yTest: the semantics tree has the seven actions and the parts list; choosing a part raises the answer bar; the list is identical in 3D and stills modes

## P24.23 [S] :render:scene3d: The real renderer, tested where it can run

Depends on: P24.09, P24.15, P24.16

Files:
- `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentRenderTest.kt`
- `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentLifecycleTest.kt`
- `tools/device/test-3d.sh`

Instrumented tests for what fakes cannot prove, runnable on a phone or on an emulator with OpenGL ES 3. Render the fixture box at four known camera yaws into an offscreen surface, read the pixels back and assert the dominant colour of the centre region matches the face that should be visible (a coarse check that survives driver differences). Pick at the centre for each yaw and assert the expected hotspot or none. Open and close the viewer 50 times and assert the accounting returns to baseline and no native crash occurs. Rotate the device mid-load. The script runs the suite and writes the result with the device model and driver string.

Done when:
- [BUILD] the instrumented tests compile
- [DEV] both suites pass on at least one phone or emulator, with device and driver recorded (pending-device)

## P24.24 [S] :benchmark: The viewer on a device

Depends on: P24.17, P17.21

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/ViewerBenchmark.kt`
- `tools/device/bench-3d.sh`

Macrobenchmark with the fixture and, when one exists, a real model at budget: open the pin, open the viewer, wait for the first frame, orbit for 5 seconds, pinch twice, rest for 3 seconds, close. Report: time from tap to first 3D frame (budget 400 ms warm, 900 ms with a cold engine), frame timing while orbiting (budget: P95 within the frame budget on the Reference class, at most 5 percent over on the Mid class), frames drawn during the 3-second rest (must be zero), memory added, and skin temperature change over ten repetitions where the device reports it.

Done when:
- [BUILD] the benchmark compiles
- [DEV] the five figures recorded against budget for both device classes (pending-device)

## P24.25 [S] :render:scene3d: Phase 24 gate

Depends on: P24.20, P24.21, P24.22, P24.23

Files:
- `docs/book1/phase-24-report.md`
- `docs/model-brief.md`
- `docs/ledger.csv`

Report: fault matrix result, accounting result, native size and alignment figures, quality table, and which device checks are pending. Write `docs/model-brief.md` for the owner: every pin of Episodes 1 to 6 whose description is a physical object (from the compiled pin list, by id and title only, with no story reasoning), the budget each model must meet, what an artist must deliver (the model, two or more stills from named angles, hotspot node names), and the size each one adds to its episode pack. State plainly that Episode 1 is complete without any model and that each model is an optional upgrade.

Done when:
- [BUILD] `gate` green
- [DEV] rendering tests and benchmark (pending-device)
- [DOC] report and model brief exist

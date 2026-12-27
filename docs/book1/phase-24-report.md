# Phase 24 · Inspecting physical evidence

A pin with an object binding can open on a still, move into a live view after its first frame, and fall back to the same named regions on photographs. The practice story remains playable without any models. The physical-object candidates and artist limits are in [the model brief](../model-brief.md).

## Reopening the viewer after the preview

- P24.05 · a31da6cb draws on the publication callback itself. A duplicate invalidation fired at 83,333,335 ns after the first draw at 66,666,668 ns in the deliberately broken clock test. Restoring the code left one draw on publication and zero more through the end of the 180-tick simulation.
- P24.09 · 788e076c delivers a native linkage error to the engine owner after asset disposal. Replacing the reason with a model failure and allowing a queued replacement each broke a test. Failed native engines cannot start the queued read.
- P24.20 · cc83923a reports the first startup failure once before retiring the active viewer through the holder. Disabling first suppressed that diagnostic in the negative control.
- e_scene built the repairs, e_check confirmed 41 passing cases across six suites and checked the seven changed files. e_watch reviewed the frame timing, fallback and teardown paths. No reference changes. Physical GPU and idle measurements remain pending.

### Closing from a progress update

At 579c9b5d the viewer can close from a progress or ready observer after
the native call returns. The model is released before its provider.
e_check removed this ordering guarantee and the new regression failed.
Restoring it passed 13/13 loader cases. A separate probe closed at each
of seven notification points and observed no late work. Focused ktlint
and detekt covered both changed files with zero findings. These are host
results. The physical viewer and GLES 3 checks remain open.

## Edition 15 · Viewer restoration

The previously failing restored-viewer close path passed once on the joined
debug app with a simulated native renderer. After closing, the detail
controls returned without the dismissed introduction. A single tap opened a
fresh viewer. The selection, state hash and committed count stayed unchanged.
This still needs the real renderer checks on a device.

## What was tested

The [renderer decision](../adr/0010-3d-stack.md) explains why three alternatives were set aside. Removing the turntable line from a copy left two of three reasons and failed the review. After restoration both files matched the originals. All nine [artist guidance](../3d.md) checks passed.

The fixture has 24 vertices, 12 triangles and two hotspot nodes. Regeneration produced identical 1,744-byte GLBs. The front and back views have matching targets. The model binding tests also cover a missing node, missing stills, a budget overrun and an unconverted texture. Artist inputs accept ordinary images. The box is untextured. Textured package inputs require KTX2. The shared 20,000-triangle ceiling is stricter than the viewer's 30,000 ceiling.

All ten injected failures ended in stills without a crash. Fifty open and close cycles returned the fake native handles to their starting counts. Idle release returned the count to zero. A replacement now retires the previous viewer before a new lease is acquired. A disallowed probe leaves the current viewer alone. A failed native destruction disables unsafe reuse and preserves the first reported reason.

The camera and hit tests ran without loading a native library. Three reviewed captures cover the loading still, a visible fake frame and an answer awaiting confirmation. They verify the layout and input states. The native frame, lighting and contact response still require hardware.

## Quality and memory

| Device or condition | Scale | Edges and shadows | Motion and lighting |
| --- | --- | --- | --- |
| Reference at rest | 1.00 | 4 samples, 2,048 px | Ambient occlusion and 0.04 bloom |
| Mid | 0.85 | FXAA, 1,024 px | Both costly lighting effects off |
| Floor by default or no GLES 3 | Stills | Matched front and back views | No native frame loop |
| Moving on Reference | Up to 1.00 | Quality allowance controls multisampling | Restore costly shading 200 ms after settling |
| Lowest active rendering allowance | 0.70 | FXAA | Idle turn and costly shading off |

Dynamic scaling has a 0.60 floor. The tier policy sheds idle turning, shading, multisampling and then scale. The fake frame clock recorded zero idle frames over three seconds.

The two-map fixture costs 699,076 bytes on ETC2 plus raw RGBA8 and 436,960 bytes on ETC2 plus BC3. Preflight rejected six malformed variants before native loading. Filament 1.82.0 on Android controls the actual transcode target through gltfio. The standalone selector covers ASTC. The shipped provider exposes ETC2 for sRGB, BC3 where supported and RGBA8 fallback. It offers no ASTC override. Linear images stay at or below 256 pixels per side and preflight enforces the 48 MB viewer budget.

## Hardware and integration

The real suites compile for the GLES 3 path. Run [test-3d.sh](../../tools/device/test-3d.sh) to inspect rendering, orbit, picking, rotation, teardown and idle frames with the device and driver recorded. Run [bench-3d.sh](../../tools/device/bench-3d.sh) on both phone classes for the five viewer metrics. These results are pending-device.

A host check reproduced three ways the device scripts could pass incorrectly. These were no instrumentation results, a skipped method and an 8,300,001 ns orbit P95 rounded to 8.3 ms. The revised scripts require all four fresh passing methods, ten pairs of complete trials and unrounded timing. The checker ran four renderer cases and nine timing cases against simulated commands. Three valid inputs passed and ten defective inputs failed. Both scripts also preserved a device command's failure even when the command printed a connected state.

A separate host test supplied only three of the four renderer results. Removing the required mid-load rotation method from the driver let this incomplete report pass. Restoring the method rejected the partial report and accepted all four simulated results. A phone or emulator still has to run the real suites.

The first player rehearsal used a temporary adapter at the detail screen. The later run below uses the installed evidence plugin. The benchmark has its own activity with the fixture. No practice episode was edited to introduce a 3D item.

## Playing through the viewer

Five routes passed in 30.324 seconds. The robot selected a held pin, opened it, chose a part, cancelled, backed out, saved, closed and reopened the session. Each route restored the held pin and the same world hash with no unconfirmed choice. The robot then confirmed an answer and reached the end. The checker and watcher compared all 52 actions across a fake 3D frame, an explicit switch to photographs, an unsupported renderer, a disabled preference and a loading failure. The robot used a memory-backed store. No claim is made for cold process restore or GPU timing.

A lookup accepts an explicit grant only for the matching pin. Repeated grants need the actual acquisition site. Only a matching episode, playback, question and asset can open an answer. Tool names can vary. The viewer retains no option labels or correct regions. A miss stays distinct even when a region uses the usual miss ID. All four settings references were recorded again and reviewed at normal and large sizes in light and dark modes.

The renderer suite passed 60 of 60. The model compiler and the sound and binding references passed 16 of 16 together. The first integration build completed 481 tasks including both instrumented test compilations and the benchmark. The reviewer removed the engine teardown guard in a scratch copy and two of nine cases failed. The viewer state suite passed four of four, then rejected a deliberately stale pick when the epoch comparison was removed.

## Download and alignment

The two isolated release builds used the same trial identity and device profiles. They provide a paired measurement for the 3D work before later host repairs. [Size details](../size.md) include the exact package inputs and per-library figures.

| ABI | Before, bytes | After, bytes | Growth, bytes |
| --- | ---: | ---: | ---: |
| arm64-v8a | 1,979,526 | 5,161,409 | 3,181,883 |
| armeabi-v7a | 1,979,274 | 4,856,950 | 2,877,676 |

The arm64 increase leaves 3,318,117 bytes under the 6,500,000 limit. The base has 9,838,591 bytes left under 15,000,000. All eight packaged libraries passed the 16,384-byte alignment check and had no `.symtab` or debug sections. All eight retain the dynamic symbols in `.dynsym`. Compressed lighting entries occupy 52,919 bytes. Neither release contains the benchmark object or its two photographs. The [model brief](../model-brief.md) covers nine optional candidates from 35 compiled pin records.

## Joined gate

The Phase 24 run started at 7b9bb3d9 with D at 4d9e7c15. It finished in 859 seconds of wall time. Gradle reported 774 actionable tasks, 275 executed, 38 from cache and 461 up to date. Thirteen tasks failed. Across 22 modules, 1,765 of 1,789 cases passed, 24 failed and none were skipped. Each of the two title simulations ran 400 routes and reported zero faults, soft locks, invariant violations or failed rules.

| Area | Passed | Failed | Finding in that run |
| --- | ---: | ---: | --- |
| App | 50 | 1 | The debug request for vibration conflicts with the no-permissions test. |
| Chat | 365 | 4 | Timing, list order, one reference image and the message information sheet. |
| Evidence | 75 | 1 | A JSON field reader matched the text lookup guard. |
| Engine | 315 | 2 | Outdated pace bound and 15,221.75 replay inputs per second against 20,000. |
| Compiler | 236 | 1 | Episodes 1 and 5 took 28.133 and 15.146 ms against a strict 15 ms limit. |
| Simulation | 68 | 5 | Four route and transcript checks plus the cross-JVM digest. |
| Phone | 176 | 10 | Nine methods could not find their reference images. The opening robot stopped after 64 actions at prefix 7. |
| Remaining modules | 480 | 0 | Includes 60 scene3d tests, 22 FX tests and 69 media tests. |

The other six failing tasks were style, static analysis, genericity, Compose stability, benchmark compilation and ledger verification. The ledger reflected five earlier test failures. The Linux argument limit prevented static analysis from running. The branch's passing checks and the focused reruns below do not turn the joined gate green.

### Targeted repairs

The gate began before the routing repair and mixed the new caller with the old benchmark signature. The repaired phone takes the observed route and title state without adding a subscription. The compiler flagged three unstable parameters at that entry before the change and zero afterwards. The joined Compose check still lists 320 issues elsewhere. A separate reviewer passed nine startup, restore, folding and robot checks. Both routes preserved all 193 signal IDs and all 83 audio requests in order.

All 21 focused app, effects and lighting tests passed. The shared genericity check passed after a credit stopped using a reserved word. The two FX formatting findings were corrected. Eleven findings remain in chat and the UI kit.

The JSON reader now names a string field explicitly. Both binding tests and both text checks passed unchanged. The benchmark manifest retains the picker and adds the viewer. The merged manifests contained one of each in benchmark, zero of either in debug and zero of either in release.

On the settled sources the debug app compiled and the benchmark, release and benchmark test compilation checks passed. The latter build completed 135 tasks in 22 seconds. The reviewer also swapped in the pre-E wallpaper in isolation. All nine shell methods still lacked originals and zero of 3,625,260 rendered pixels changed.

The isolated replay of 200 journals and 2,100 inputs reached 35,123.03 inputs per second and passed. The separate pack reader still missed the limit for Episode 1. Its six medians were 23.867, 7.050, 6.272, 6.401, 6.616 and 8.350 ms. The original limits are unchanged. A separate [reader comparison](../questions/E.md#phase-24-joined-checks-with-d-at-4d9e7c15) checked both orders with and without the 161 bytes of staging data. Its warmed timings do not replace the failing reader check.

### Answers stay with the question

Six mounted regressions reproduced stale input before the repair. A held still-image press and a delayed 3D tap could finish after the question changed. A retained screen-reader choice or earlier Confirm or Cancel callback could act on the new selection. Closing the viewer also needed to retire outstanding actions. Input now belongs to the question that received it. The two answer buttons belong to the selection shown at that moment, even when the player selects the same region twice. The six tests check current actions as well as stale ones.

The initial six tests failed on the previous implementation. All six passed after the repair with additional assertions for same-region reselection and fresh confirmation. The reviewer compared all three captures and found zero changed pixels out of 691,200. The joined check passed all 25 viewer cases including five image checks, plus two live motion, two restore and two folding checks in the app. The debug, benchmark and release builds compiled. This targeted run completed 389 tasks and left the earlier gate result unchanged.

The reviewer then found a lost tick when a screen reader activated a current answer. A valid Confirm or Cancel now issues one tick for either input method. Reusing an earlier accessibility action issues zero ticks and submits no answer. The tests count requests to the haptic player. Device feel is still unmeasured. The final targeted run passed all eight mounted input cases and all five viewer image checks without a background exception.

### Keeping a clue under the same point

When the player enlarged and panned a photo, turning the phone could leave the entire picture outside the frame. The viewer now scales the pan by the change in fitted image size, then clamps each axis. The same region remained selectable in all 21 simulated sizes, up from 2. The replay produced zero blank frames, down from 12. In a separate check a 90 px pan in a 360 px square became 22.5 px in a 90 px square. Removing only the rescaling caused the target to miss. Restoring it passed the test, including the final selection after widening the frame. The eight still and viewer checks passed. A physical rotation remains part of the device run.

### Checking the texture the renderer will use

The Android loader can prefer an optional WebP source over the Basis image that supplied the memory estimate. A selected WebP override now produces an extension diagnostic when binding and fails before native allocation when loading. Declaring the extension without using it, an ordinary fallback and an unrelated optional extension still work. The inspector and binding tests passed 13 of 13. The loader, format and source tests passed 15 of 15. A separate reviewer compared seven packaged variants on two simulated capability sets. Compiler and runtime agreement rose from 10 of 14 to 14 of 14. Hardware rendering remains open.

### Installed evidence plugin with D at 1f5ed4c5

The joined host now supplies the viewer through the installed evidence plugin. It resolves only a held story pin for the current playback. A missing hash, a placeholder or an ambiguous grant leaves the ordinary detail intact. Loading is scoped to that detail. Two focused tests cover grant validation and bounded asset reads.

All six fixture routes passed in 32.3 seconds. The robot opened the board, selected a held pin, opened the object, cancelled its first choice, went back, saved, closed, restored and reopened. Each restored state matched its saved hash. Confirming the choice then ended the episode without a rejection. The watcher matched 62 logged clicks against the earlier traces and inspected the three existing viewer images. The final driver loaded the compiled installation, viewer hook and image reader directly.

The routes covered simulated 3D, a switch to photographs, a renderer fault, disabled 3D, unavailable hardware and the production still-image reader. The last route read two packed images off the main thread and requested zero model bytes. Both installed practice packs currently have zero model assets. These runs use a synthetic held pin and test the installed plugin from the board onward. The real renderer still needs a device.

The benchmark picker now accepts the phone image wrapper for drawing. Prefetch still uses asset references. Benchmark compilation passed. The newly generated Android manifest declares the chat, picker, comparison and viewer activities exactly once each. The viewer hardware run is pending.

### Changing device conditions during inspection

A queued critical memory warning used to miss a viewer that opened between the warning and the next main-loop turn. Both an active replacement and a reopening from idle reproduced the leak. Cleanup now follows the viewer using the affected engine and ignores a newer engine. All twelve engine-holder and six accounting checks passed. Two independent queue checks covered overlapping and reentrant releases. Each affected engine was destroyed once.

A live change from Low to High kept the second photo visible and the next opening requested High. A change to Standard preserved the active selection and applied to the next opening. Returning to Low left that view intact until an injected critical fault switched to usable stills. Both packed photographs were read once each. After two early crashes, safe mode forced stills through prompt dismissal. A normal launch again respected the saved preference.

Six in-place folds and rotations preserved the live confirmation, the world hash and either the 15° camera pose at distance 2.88 or the second photo. Two same-process activity recreations restored the board and active question but lost the detail and unconfirmed part. Neither submitted an answer. Manual reopening and fresh confirmation succeeded. The board handoff is in [E’s questions](../questions/E.md). These exercises used the real installed board and a simulated native viewer.

### Submitted frames and picking

The fixture checker matched 1,600 rays and four face centers. The orbit benchmark measures the longest renderer stage per submitted frame. It counts missed attempts separately and excludes pinch and rest. Two frame-history tests and eight gesture and loop tests passed. Removing GPU time caused one of the two history tests to fail.

In a simulated 120 Hz run, 599 refresh gaps of 8,333,333 ns were replaced by the actual 600 submitted samples of 4,000,000 ns each. The reader counted 30 missed attempts and excluded 50 pinch frames. Two accepted and eleven deliberately rejected reports verified the driver. All three invocations target the selected app. The generated test manifest exposes the chosen package. Presentation time, hardware picking and device frame limits remain unmeasured.

### Evidence and bookmarks at D e59fff1b

The production install shares a single proof link with chat and carries the viewer, recent pins and bookmarks together. The image reader accepts repeated references to the same verified still. A conflicting hash, placeholder, missing hash or wrong type hides only that ID in either order. All four media tests passed.

The independent driver passed six installed routes in 35.007 seconds. It checked selection, cancellation, confirmation, return to the board and restoration of the world hash across the model and photograph paths. An additional activity recreation test confirmed a remaining limitation in the board. The question and held pin survived, the renderer closed and nothing was submitted. The board did not automatically reopen the selected detail. Tapping the pin again restored access to the viewer.

### Texture checks before native loading

A pre-transcoded ASTC or ETC block cannot be passed to the Basis loader. The compiler still inspects the dimensions of an artist's texture, then rejects a declared GPU format at binding. All 17 metadata and binding tests passed. Removing either the header flag or the binding check caused a failure.

Before allocating renderer resources the installed preflight now checks the full identifier, element size, format, color model and supercompression. It accepts ETC1S with BasisLZ and UASTC with raw or Zstandard payloads. Seventeen model controls on two capability profiles produced 34 expected outcomes, including 12 new refusals and 22 unchanged outcomes. Five malformed controls pass metadata inspection and are rejected by preflight. These are header checks, not a pixel decoder.

Four choice tests and four preflight tests passed. Removing either identifier validation or element-size validation initially escaped the small unit suite. The new regression test failed separately under both changes. Two more mutations removed the format check and admitted a mismatched codec. Both failed tests. The anisotropy values of 4 and 1 are policy caps. The Android loader does not expose the bound sampler or an ASTC preference. No native filtering or physical GPU result is claimed.

### Missing lights and one-line regression checks

Studio generated three gradient skies with one or two rectangular light panels apiece. Filament cmgen 1.82.0 filtered the panoramas into the desk, office and night maps. The [asset register](../../render/scene3d/src/main/assets/rigs/README.md) records the sources and redistribution terms.

A missing night light originally passed the generator on both an empty destination and one holding old lights. The generator now stages the complete set and checks the total before publishing. Both missing-light cases and the 522,576-byte oversized example failed. In that original run the three regenerated files matched the originals byte for byte at 129,356, 129,376 and 129,376 bytes. The total is 388,108 bytes. The two named-output checks also matched.

Replacing a single built-in used to allow a combined 1,000,001 bytes. The script now adds the replacement to its two peers before writing. Twelve controlled cases passed. A separate twelve-case review accepted 999,999 and 1,000,000 bytes, rejected 1,000,001 total or 350,001 for one map and preserved the originals on all six rejections. Removing the combined check reproduced the failure. That separate review also regenerated and matched all three original maps, totalling 388,108 bytes.

The independent reviewer verified failures for incorrect rotation, a retired engine lease, surface destruction order, hidden drawing, a wrong fixture node, a lost model publish and fixed lighting yaw. All seven corresponding clean checks passed.

The camera, gesture, hotspot, quality, accounting and fault tests passed 26 of 26 cases on the original code. One-line changes separately removed the zoom clamp, edge exclusion, smaller-hit priority, render scale reduction, rig lease decrement and fallback to photographs. All six changes failed tests. The selection and accessibility tests passed six of six and rejected a stale pick and a dropped part action in isolated runs. Four native library tests and three download report tests passed. Weakening page alignment or disabling the download ceiling caused one failure each. These checks do not replace the final signed bundle measurement or a device run.

### Visible answer controls and named actions

The object captures use the same themed page as the player. Only the scene is a fixture still. Removing the answer controls in a separate copy changed 20,931 pixels in the answer frame and none in the loading or showing frames. Removing Reset cut the accessibility list from seven to six and failed the parity assertion. The checker repeated both single-line changes independently. Both restored controls passed and all three 360 × 640 frames matched exactly.

### Picture metadata and grant ownership at 816cd58c

The compiler records the two stills on their model grant. It keeps media picture geometry and file details on the message that owns them. The independent checker moved the stills by one instruction. The pack still decoded, but the new assertion failed on the grant. Eight model compiler cases, nine picture cases and all fifteen viewer cases passed. The mounted phone shares proof links with the board and feeds the updated pin history into the same viewer. Six joined routes repeated 62 clicks in order and kept all six world hashes on reopening. This checks a simulated scene in a live slot. It does not verify recovery after activity destruction.

### Held clue restored through the joined board

D at 7b53faca now saves a selection for the current playback and question. The first integrated recreation returned to the correct detail but left the object viewer closed. The installed viewer now reads the selection once, after resolving the current grant and model. It checks the active question and available part before selecting anything. Back and Close clear the saved viewer immediately, leaving just the held detail. The live dock stays tucked while the object is open.

All 37 focused tests passed. The independent activity driver selected a part, recreated the host and checked the same world and question on two paths. The first used a fresh renderer and waited for the first frame. The second fell back to the first of two photographs. In both, the old confirmation did nothing, Cancel cleared the choice, and only a new explicit confirmation changed the world. Removing the line that restores the selected part failed the driver. The scene used a simulated renderer, so these results establish UI behavior only. The dismissed introduction returning after closing the viewer is recorded for D in [the integration notes](../questions/E.md).

### Restoring the selected side on D 20c3c2f6

A selection on the back of an object could reappear above its front photo after a fallback to stills. The viewer now finds the selected region before restoring the answer. It keeps a matching page and never submits on restore. All seven isolated cases passed. Disabling the page choice broke two cases, a device with only photos and a renderer failure before the first frame.

A tap while loading could also outlive the double-tap delay and change a restored choice. The viewer now arms a tap only after the first frame. Removing that guard replaced the back with the front in the focused check. Restoring it preserved the back.

The joined run passed 460 tracked tests across 11 modules and failed three temporary probes. The first probe stalled on a scene-local question. The other two failed to open the title after that interruption. The retry entered Evidence before granting the object and closed the activity on every exit. The scene case remains in [E's findings](../questions/E.md).

The joined activity loaded a synthetic box through the real Evidence launcher, opened a held pin and restored its pending choice after recreation. Two restore routes passed with a fake renderer. The high-tier route waited for a new first frame. Forcing the LOW tier opened the second photo without a second renderer. It showed 2/2 and carried the back choice. In each case the old confirmation was ignored, Cancel cleared the answer and only a new explicit confirmation submitted it. Disabling selection restoration broke both routes. The third route failed after Close when the dismissed introduction covered the detail. See [E's findings](../questions/E.md).

Automatic renderer loss after the first frame now carries an unconfirmed choice to its own photo only if the question is unchanged. All nine isolated cases passed. Bypassing this transfer lost the back choice. Testing only for the presence of a question leaked the choice to a replacement question during teardown. The old confirmation submitted nothing. Repeating the fresh confirmation submitted once. After this change the six binding tests passed on the joined classes. The first runner stayed open after reporting results, so the JUnit command line confirmed six passes and exited cleanly.

### P24.19 · Native lighting lifetime

At f032f51f the environment texture stays counted until its native release
completes. The indirect light is released first. A model can fail before
the lighting handles close. Dropping that model leaves the cubemap in the
totals until teardown succeeds. Returning to the former empty release
callback failed four of six tests. Restoring the guard passed all six,
including a cubemap created without a usable indirect light. These use
the production handle stack with fake native releases. The physical
memory increase and real driver behavior remain unmeasured.

## Open items

Earlier marks, the shared gate and device measurements remain outstanding. The native texture format limitation above is with the planner. Model inspection and the verified fallback paths can be exercised separately. See [the ledger](../ledger.csv) for the current prerequisite marks and [E's notes](../questions/E.md) for ownership.

## Results by pocket

The table lists files changed here. A dash indicates retained code that was checked without a source edit. Shared wiring is listed where introduced. Status follows the prerequisite chain in the [ledger](../ledger.csv).

| Pocket | Changes | Measurements | Checked by | Watched by |
| --- | --- | --- | --- | --- |
| P24.01 · waiting | `docs/3d.md` `docs/adr/0010-3d-stack.md` `docs/architecture/modules.toml` `render/scene3d/build.gradle.kts` `render/scene3d/consumer-rules.pro` `script/compiler/build.gradle.kts` | ADR0010=1, guide=1, alternatives=3, reasons=3, artist_checks=9, omission_caught=1, restored_documents=2 | 4 | 2 |
| P24.02 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/api/ModelRef.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Viewer3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/fake/FakeScene3d.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/FakeScene3dTest.kt` | fake_tests=4, api_class_files=16, native_types=0, purpose_mutations_caught=1, restored_cases=1 | 4 | — |
| P24.03 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/EngineHolder.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FilamentScene3d.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/EngineHolderTest.kt` | holder_tests=9, probe_descriptions=5, joined_holder_tests=12, queued_trim_regressions=3, independent_queue_tests=2, purpose_mutations_caught=1, restored_cases=1, 546409dc_deadline_ms=60000, delayed_mutant_ms=60001, before_mutant_failures=0, after_mutant_failures=1, restored_tests=12/12, ktlint_exit=0, detekt_smells=0 | 4 | — |
| P24.04 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt` | surface_tests=2, purpose_mutations_caught=1, restored_cases=1 | 4 | 1 |
| P24.05 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/RenderLoop.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelLoader.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeViewer.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/ModelLoaderTest.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/RenderLoopTest.kt` | loop_tests=4, publication_draws=1, simulated_ticks=180, idle_frames=0, duplicate_draw_caught=1 | e_check | e_watch |
| P24.06 · waiting | `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbInspector.kt` `script/compiler/src/test/kotlin/studio/script/compiler/GlbInspectorTest.kt` `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbMetadata.kt` `script/compiler/src/main/kotlin/studio/script/compiler/assets/ImageHeader.kt` | inspector_tests=6, header_tests=9, header_mutations_caught=1, b4ab3b6a_synthetic_compiler=16/16, guard_failures=4, restored=4/4, min_ktx2_header_bytes=80, external_methods_excluded=2, b4ab3b6a_mini_model=1/1, shared_distinct_compiler_tests=17 | 4 | — |
| P24.07 · waiting | `docs/bindings.md` `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbInspector.kt` `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbMetadata.kt` `script/compiler/src/main/kotlin/studio/script/compiler/assets/ImageHeader.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/ModelBinding.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt` `script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetManifest.kt` `script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt` `script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt` `script/compiler/src/test/kotlin/studio/script/compiler/GlbInspectorTest.kt` `script/compiler/src/test/kotlin/studio/script/compiler/ModelBindingTest.kt` `script/compiler/src/main/kotlin/studio/script/compiler/emit/Emitter.kt` | binding_tests=6, reference_tests=1, fixture_hotspots=2, stills=2, binding_after_source_check=7, compiler_parity=14, packaging_tests=8, typed_mutations_caught=1, joined_model_tests=8, joined_picture_tests=9, misplaced_grants_caught=1, b4ab3b6a_shared_synthetic_compiler=16/16, external_methods_excluded=2, 9d89e47f_mini_binding=1/1, case_s=10.537, suite_s=10.549, stills=2, hotspots=2, shared_distinct_compiler_methods=18, dfea55d7_compiler=2/2, comparison_mutation_caught=1, restored=1/1, staging=3/3, distinct_compiler_methods=19 | 4 | — |
| P24.08 · waiting | `titles/_fixtures/mini/assets/models/README.md` `titles/_fixtures/mini/assets/models/box-back.webp` `titles/_fixtures/mini/assets/models/box-front.webp` `titles/_fixtures/mini/assets/models/box.glb` `tools/assets/make_fixture_model.py` `tools/assets/model.sh` | generations=2, identical=1, fixture_bytes=1744, triangles=12, vertices=24, hotspots=2, purpose_mutations_caught=1, restored_cases=1, SIM#1=generations=2, DOC#1=docs/3d.md, D_decoded_stills=2, still_side_px=256 | 4 | 1 |
| P24.09 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelLoader.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelPreflight.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeModel.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/ModelLoaderTest.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FilamentScene3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeViewer.kt` | loader_tests=13, notification_points=7, disposal_mutations_caught=1, ktlint_exit=0, detekt_findings=0, cancellation_stages=4, linkage_regressions_caught=2, replacement_reads=0 | e_check | e_watch |
| P24.10 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelPreflight.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/ModelPreflightTest.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/TextureChoiceTest.kt` | texture_tests=4, es3_bytes=699076, bc3_bytes=436960, malformed_rejected=6, source_override_tests=1, source_variants=14, preflight_tests=4, runtime_controls=34, new_rejections=12, unchanged_results=22, runtime_mutations_caught=4, metadata_only_accepts=5 | 4 | — |
| P24.11 · waiting | `render/scene3d/src/main/assets/ground.filamat` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/StudioLight.kt` `tools/assets/ground.mat` | light_tests=2, purpose_mutations_caught=1, restored_cases=1 | 4 | 1 |
| P24.12 · waiting | `docs/size.md` `render/scene3d/src/main/assets/rigs/README.md` `render/scene3d/src/main/assets/rigs/desk.ktx` `render/scene3d/src/main/assets/rigs/night.ktx` `render/scene3d/src/main/assets/rigs/office.ktx` `tools/assets/make_rig.sh` | rigs=3, raw_bytes=388108, sources=3, licenses=3, missing_sets_rejected=2, oversized_rejected=1, identical_rigs=3, combined_bytes=388108, named_regenerations=2, SIM#1=rigs=3, DOC#1=docs/3d.md, omitted_light_mutations_caught=1, named_budget_cases=12, independent_boundary_cases=12, safe_rejections=6, highest_accepted_bytes=1000000, first_rejected_bytes=1000001, sum_guard_mutations_caught=1, restored_map_matches=3, D_pair_runs=2, D_matching_pairs=3, D_total_bytes=388108, D_desk_changed_bytes=1, D_office_changed_bytes=2, D_night_changed_bytes=0 | 4 | 1 |
| P24.13 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/camera/OrbitCamera.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/OrbitCameraTest.kt` | orbit_tests=5, purpose_mutations_caught=1, mutant_test_failures=1, JVM#1=OrbitCameraTest 5/5, framing_60_instead_of_70_rejected=1 | 1 | 2 |
| P24.14 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/PointerInput.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/host/ViewerGestures.kt` | gesture_tests=5, purpose_mutations_caught=1, mutant_test_failures=1, JVM#1=ViewerGesturesTest 5/5, density=2, edge_47px_pass_through=2, edge_23_instead_of_24dp_rejected=1, mounted_moves=60, extra_compositions=0 | 1 | 2 |
| P24.15 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FilamentScene3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeRenderer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeViewer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/pick/Picker.kt` | hotspot_tests=4, purpose_mutations_caught=1, mutant_test_failures=1, JVM#1=HotspotMathTest 4/4, strict_hit_rejected=1, 6179116d_stale_miss_mutation_caught=1 | 1 | 2 |
| P24.16 · waiting | — | quality_tests=2, purpose_mutations_caught=1, mutant_test_failures=1, JVM#1=QualityTest 2/2, recovery_199_instead_of_200ms_rejected=1 | 1 | — |
| P24.17 · waiting | `app/src/main/hub/kotlin/studio/app/HubBridge.kt` `app/src/main/kotlin/studio/app/PreferenceHost.kt` `app/src/main/kotlin/studio/app/PlayPhone.kt` `app/src/main/kotlin/studio/app/PluginWiring.kt` `app/src/main/kotlin/studio/app/RootScreen.kt` `app/src/main/kotlin/studio/app/ViewerMedia.kt` `app/src/test/kotlin/studio/app/ViewerMediaTest.kt` `apps/evidence/build.gradle.kts` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectBinding.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectQuestions.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectSession.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/StillPages.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/ObjectA11y.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/ObjectViewerState.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/SessionHotspots.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectBindingTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectInteractionTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectQuestionsTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerTest.kt` `apps/evidence/src/test/snapshots/ObjectViewer-answer-w360dp-h640dp-night-1.0.png` `apps/evidence/src/test/snapshots/ObjectViewer-loading-w360dp-h640dp-night-1.0.png` `apps/evidence/src/test/snapshots/ObjectViewer-showing-w360dp-h640dp-night-1.0.png` `platform/src/main/kotlin/studio/platform/Settings.kt` `platform/src/test/kotlin/studio/platform/SettingsStoreTest.kt` `ui/settings/src/main/kotlin/studio/ui/settings/SettingsScreen.kt` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-night-1.0.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-night-1.3.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-notnight-1.0.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-notnight-1.3.png` | viewer_tests=5, viewer_state_tests=4, binding_tests=2, scope_tests=2, shot_tests=5, captures=3, initial_routes=5, saved_hash_differences=0, stale_input_cases=6, stale_submissions=0, grant_tests=2, installed_plugin_routes=6, logged_clicks=62, restore_differences=0, off_main_photos=2, display_changes=6, lost_live_confirmations=0, recreated_hosts=2, restored_boards=2, restored_dialogs=0, implicit_answers=0, d59_media_tests=4, d59_routes=6, d59_route_failures=0, visible_restored_board=1, auto_reopened_details=0, purpose_mutations_caught=1, mutant_test_failures=1, answer_control_mutation_pixels=20931, clean_overlay_pixels=691200, overlay_mismatches=0, d816_viewer_tests=15, d816_registration_tests=3, d816_installed_routes=6, d816_route_clicks=62, d816_reopened_hash_differences=0, joined_clue_tests=37, restored_viewers=2, automatic_submissions=0, stale_confirmations=0, explicit_submissions=2, region_mutations_caught=1, saved_fields_after_dismissal=1, JVM#1=viewer_tests=5, SHOT#1=captures=3, d20c3_high_restore=1, d20c3_loading_tap_tests=1, loading_tap_mutations_caught=1, restored_renderer_reused=0, stale_callback_submissions=0, restored_selection_mutation_failures=2, D_viewer_still=42/42, D_shot_cases_included=7, 95a3bba5_grant_binding_question_board=18/18, omitted_grant_failures=1/3 | 1 | 2 |
| P24.18 · waiting | `app/src/main/kotlin/studio/app/RootScreen.kt` `app/src/main/kotlin/studio/app/ViewerMedia.kt` `app/src/test/kotlin/studio/app/RecoveryTest.kt` `app/src/test/kotlin/studio/app/ViewerMediaTest.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/StillPages.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt` | stills_tests=2, swipe_tests=3, session_tests=7, saved_setting_tests=3, setting_captures=4, resize_tests=1, resize_targets=21, resize_hits=21, blank_frames=0, scale_mutation_caught=1, viewer_media_tests=3, tier_transitions=3, still_image_reads=2, recovery_cases=1, forced_3d_in_safe_mode=0, d20c3_low_restore=1, restored_page=2, restoration_cases=7, wrong_side_mutation_failures=2, renderer_loss_cases=9, loss_mutations_caught=2, binding_tests_after_loss=6, duplicate_submissions=0, JVM#1=StillsViewerTest 2/2, swipes=3/3, omitted_selection_failures=2/5, mounted_tap_mutation_caught=1 | 1 | 2 |
| P24.19 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeModel.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeRenderer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/StudioLight.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/RigAccountingTest.kt` | accounting_tests=6, cycles=50, critical_replacement_cases=2, surviving_old_engines=0, joined_accounting_tests=6, purpose_mutations_caught=1, mutant_test_failures=4, rig_tests=6, rig_mutant_failures=4, rig_restored_failures=0, ktlint_exit=0, detekt_smells=0, changed_files=4 | 1 | — |
| P24.20 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Faults.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/FaultMatrixTest.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FilamentScene3d.kt` | fault_tests=5, injected_faults=10, startup_logs=1, missing_log_caught=1, failed_state_identity=10/10, wrong_asset_mutation_failed=1, restored=5/5 | e_check, w_check | e_watch |
| P24.21 · waiting | `app/build.gradle.kts` `build-logic/convention/src/main/kotlin/SizeReportTask.kt` `build-logic/convention/src/main/kotlin/studio/build/NativeReport.kt` `config/native-allow.txt` `docs/size.md` `build-logic/convention/src/main/kotlin/CheckNativeLibsTask.kt` `build-logic/convention/src/main/kotlin/CheckReleaseContentsTask.kt` `build-logic/convention/src/test/kotlin/ReleaseApkNativeTest.kt` | native_checks=6, packaged=8, minimum_alignment=16384, arm64_delta=3181883, arm32_delta=2877676, arm64_room=3318117, native_budget_tests=3, alignment_tests=4, native_mutations_caught=2, BUILD#1=native_checks=6, e51bcf64_apk_controls=4, native_controls=4, content_control=1, passed=9/9, weakened_alignment_caught=1, restored=1/1, DOC#1=docs/size.md | 1 | — |
| P24.22 · waiting | `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/ObjectA11y.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectInteractionTest.kt` | accessibility_tests=2, actions=7, feedback_tests=2, current_ticks_per_press=1, stale_ticks=0, purpose_mutations_caught=1, mutant_test_failures=1, missing_reset_actions=6, restored_actions=7, JVM#1=ObjectA11yTest 2/2, named_faces=2, outside_region=1, omitted_named_action_failures=1/2, mounted_named_action_mutation_caught=1 | 1 | 2 |
| P24.23 · pending-device | `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentLifecycleTest.kt` `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentRenderTest.kt` `tools/device/test-3d.sh` | android_test_suites=2, expected_methods=4, host_script_cases=4, phones=0, fixture_rays=1600, face_centers=4, ray_misses=0, partial_report_rejected=1, missing_method_mutations_caught=1, restored_methods=4 | 1 | 2 |
| P24.24 · pending-device | `app/build.gradle.kts` `app/src/benchmark/AndroidManifest.xml` `app/src/benchmark/kotlin/studio/app/PickerBenchmarkActivity.kt` `benchmark/src/androidTest/kotlin/studio/benchmark/ViewerBenchmark.kt` `config/unmounted-allow.txt` `render/scene3d/consumer-rules.pro` `render/scene3d/src/benchmark/kotlin/studio/render/scene3d/fixture/ViewerActivity.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FrameHistory.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeRenderer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeViewer.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/FrameHistoryTest.kt` `tools/device/bench-3d.sh` | benchmark_compiles=1, host_script_cases=9, phones=0, benchmark_compile_exit=0, manifest_activities=4, history_tests=2, orbit_regressions=8, missed_attempts=30, pinch_frames_excluded=50, script_cases=13, rejected_cases=11, target_invocations=3, benchmark_only_readers=1, gpu_mutations_caught=1 | 1 | 2 |
| P24.25 · waiting | `docs/book1/phase-23-report.md` `docs/book1/phase-24-report.md` `docs/ledger.csv` `docs/model-brief.md` `docs/questions/E.md` | gate_exit=1, tasks=774, failed_tasks=13, tests=1789, passed=1765, failed=24, skipped=0, candidates=9, phones=0, BUILD#1=gate_exit=1, DOC#1=docs/book1/phase-24-report.md docs/model-brief.md | 2 | 3 |

## Deadline and model evidence after the first joined run

The P24.03 test at 546409dc checks the six ordered releases immediately at
60,000 ms. Explicit close previously hid a late timer. With a 60,001 ms
timer all twelve original tests passed and one revised test failed. After
restoring production all twelve passed. No new device measurement was made.

The P24.06 and P24.07 table entries share one 16-method synthetic compiler
run from B at b4ab3b6a. Four negative controls failed when the guards were
removed or the diagnostic reverted. All four passed after restoration.
The two mini-fixture methods were excluded from that run. P24.01 documents
the renderer choice. It does not require a new asset or hardware run.

B subsequently passed the mini-model inspection case on the matching
b4ab3b6a sources at eae3b092. Together with the 16 synthetic checks this
covers 17 distinct methods. The episode binding method is separate.
At e51bcf64 four APK, four native and one content control passed. Lowering
the required alignment from 16 KiB to 4 KiB missed a bad second LOAD.
The restored check caught it. Selected APK and bundle checks are still due.

The integrated mini binding at 9d89e47f passed 1/1 in a 10.549 s suite.
It checked the two model regions, two stills and the grant. It also
rejected a missing node, invalid camera and omitted stills. This was
the original version of the binding method, before B's alias correction.

B then strengthened the same method at dfea55d7 and added a separate
alias regression. A model and a still with the same ID but different
bytes must fail before pack generation. Equal content is allowed.
Both compiler methods and three staging methods passed. Inverting the
comparison failed the collision control, restored 1/1. This brings the
compiler total to 19 distinct methods, including the original binding
method exactly once.

## Reconciliation of the two rig comparisons and viewer evidence

At joined 0ec07044 the nine original ledger commits and 6179116d,
c57f1909 and 95a3bba5 are reachable. E lead, e_scene and e_watch reviewed
D's proposal at 56d08201. The two renderer and evidence source trees
are unchanged since 1167402e. The added measurements above belong to
those earlier runs. All nine rows remain waiting through P24.01 and
P23.25.

For P24.12 the earlier two reviews compared against their original maps.
D later generated the three rigs twice with Filament 1.82.0. The two
generations matched each other across 388,108 bytes. Compared with the
shipped desk, office and night maps they differed by one, two and zero
bytes respectively. D identified two coefficient rounding differences
and one red texel step. The size and licence checks stand separately.
No shipped asset was changed.

For P24.13–16 the restored geometry and quality suites passed 16/16.
The sixty moves without recomposition were measured by the mounted
ObjectViewerShotsTest. The gesture suite alone cannot establish this.
The stale-miss control is at 6179116d. For P24.17 the 42 checks included
seven shot cases. Only three captures were recorded. The earlier five
shot cases and the later 18 grant and restore checks overlap with these
runs. Keep the counts separate.

P24.18 used a simulated eligible tier and the selection check at c57f1909.
For P24.22 the two modes offered the same three part choices, separately
from the seven actions. ObjectViewerState, StillsViewer and ObjectA11y
are under the evidence module's objectviewer directory. The changed-file
table above lists edits only. These controls supply no physical reading,
new reference approval or proof of a live renderer on a phone.

### P24.20 · Terminal state in the fake viewer

The fault sink now drives the fake viewer and observes its state after
each of the nine requested failures and critical memory pressure. All
ten cases require the original model identity and reason. The callback
order, single log, stills signal and zero live counts remain mandatory.

On 40dd5131 with test blob 4249a11a6, substituting another model in the
fake caused the first case to fail at line 121. The filtered run had one
assertion failure in 0.607 s. Restoring the original fake at 09d1aca8d
passed all five methods in 2.555 s with zero skipped. Formatting and
static analysis passed for the changed test. The mount scan found zero
unreferenced files among 1,114. Purity, 89 restricted words, 20 seams,
38 files and three signatures passed. The command took 58 s.
w_scene prepared the test and w_check verified the coverage and source
identities. The hardware run remains separate. P24.03, .09 and .18
still await acceptance.

## P24.06, P24.07 and P24.10 · Embedded images at de3c9327

B's compiler guard joined at 239. E matched the renderer at 240.
Every image must use an embedded buffer view. The renderer checks
a nonempty declared buffer, zero to three alignment bytes, buffer
index zero, positive view length and the complete extent within
the declared length. A Basis extension no longer hides an invalid
ordinary source. An unused local WebP may coexist with the selected
Basis image. Selecting a WebP extension still fails as unsupported.
Only the selected image contributes to the texture plan.

The tests bound the last view separately from the outer payload.
A view ending at byte 128 fails for a declared extent of 127.
With the last view ending at byte 124 in a 128-byte payload, a
declared length of 125 allows three padding bytes. A declared
length of 124 leaves four and fails.

Restoring the old runtime under the new tests failed at
ModelPreflightTest lines 32, 44 and 66. Removing the compiler's
ordinary-source and unused-image guards failed at GlbInspectorTest
lines 97 and 103. The five failures were assertions. The native
resource URI check and memory ceilings did not change.

Restored at de3c9327, all 11 synthetic inspector cases, eight
binding cases, eight preflight cases, four texture choices, 13
fake loader cases and five fault matrix cases passed. The other
three compiler methods require separate inputs. No skip in the
selected 49. Both quality checks covered the four changed compiler
and renderer files. No native rendering, hardware transcode or
packaged title result is claimed here.

## P24.21 · Native library placement at f87abb4b

The bundle reader now checks each library location before counting
rig assets. Symbol files ending in .so.sym and ordinary rigs remain
valid. The prior ARM measurements, 16 KB alignment rule and both
download ceilings are unchanged.

A private runner initially resolved its setup file from the wrong
project directory and ran zero tests. With that path corrected,
allowing a misplaced library under rigs failed NativeReportTest
line 78 in 131 s. The original file restored byte for byte passed
4/4 in 25 s, with no skips or errors. These are synthetic archives.
A report file alone cannot certify native verification. The selected
release task, both archives and new paired download measurements are
still required.

### P24.21 · Rejected bundle paths at 803d28fa

B 21cd83b2 joined at 803d28fa. The report uses fixed diagnostics for
malformed native paths, unsupported ABIs and duplicates. The release task
compares the packaged inventory with the required paths and checks each
ELF before writing or logging the summary. Only an approved path can
appear in the ELF diagnostic.

On the joined tree, adding the rejected path back to the malformed-path
diagnostic failed NativeReportTest at line 81 in 289 s. Restoring the
original bytes passed all four methods in 60 s with zero skips. The
archives were synthetic. This check supplies no new download measurement
or signed release result. P24.03 and the final paired measurements remain
open.

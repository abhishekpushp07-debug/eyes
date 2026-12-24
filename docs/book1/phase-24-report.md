# Phase 24 · Inspecting physical evidence

A pin with an object binding can open on a still, move into a live view after its first frame, and fall back to the same named regions on photographs. The practice story remains playable without any models. The physical-object candidates and artist limits are in [the model brief](../model-brief.md).

## What was tested

The fixture has 24 vertices, 12 triangles and two hotspot nodes. Regeneration produced identical 1,744-byte GLBs. The front and back views have matching targets. The model binding tests also cover a missing node, missing stills, a budget overrun and an unconverted texture. Artist inputs accept ordinary images. The packaged model uses KTX2. The shared 20,000-triangle ceiling is stricter than the viewer's 30,000 ceiling.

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

The joined player rehearsal used the compiled board and viewer with a temporary adapter at the detail screen. The launcher still registers a placeholder for evidence. Session D owns the remaining connection. The benchmark has its own activity with the fixture. No practice episode was edited to introduce a 3D item.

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

The arm64 increase leaves 3,318,117 bytes under the 6,500,000 limit. The base has 9,838,591 bytes left under 15,000,000. All eight packaged libraries passed the 16,384-byte alignment check and had zero symbol or debug sections. Compressed lighting entries occupy 52,919 bytes. Neither release contains the benchmark object or its two photographs. The [model brief](../model-brief.md) covers nine optional candidates from 35 compiled pin records.

## Open items

The upstream launcher connection and device measurements remain outstanding. Model inspection and the verified fallback paths can be exercised separately. See [the ledger](../ledger.csv) for the current prerequisite marks and [E's notes](../questions/E.md) for ownership.

## Results by pocket

The table lists files changed here. A dash indicates retained code that was checked without a source edit. Shared wiring is listed where introduced. Status follows the prerequisite chain in the [ledger](../ledger.csv).

| Pocket | Changes | Measurements | Checked by | Watched by |
| --- | --- | --- | --- | --- |
| P24.01 · waiting | `docs/3d.md` `docs/adr/0010-3d-stack.md` `docs/architecture/modules.toml` `render/scene3d/build.gradle.kts` `render/scene3d/consumer-rules.pro` `script/compiler/build.gradle.kts` | ADR0010=1, guide=1, alternatives=3 | 4 | — |
| P24.02 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/api/ModelRef.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Viewer3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/fake/FakeScene3d.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/FakeScene3dTest.kt` | fake_tests=4, api_class_files=16, native_types=0 | 4 | — |
| P24.03 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/EngineHolder.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/EngineHolderTest.kt` | holder_tests=9, probe_descriptions=5 | 4 | — |
| P24.04 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt` | surface_tests=2 | 4 | 1 |
| P24.05 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/RenderLoop.kt` | loop_tests=3, idle_frames=0 | 4 | — |
| P24.06 · waiting | `script/compiler/src/main/kotlin/studio/script/compiler/assets/GlbInspector.kt` `script/compiler/src/test/kotlin/studio/script/compiler/GlbInspectorTest.kt` | inspector_tests=6 | 4 | — |
| P24.07 · waiting | `docs/bindings.md` `script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/ModelBinding.kt` `script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt` `script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetManifest.kt` `script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt` `script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt` `script/compiler/src/test/kotlin/studio/script/compiler/ModelBindingTest.kt` | binding_tests=6, reference_tests=1, fixture_hotspots=2, stills=2 | 4 | — |
| P24.08 · waiting | `titles/_fixtures/mini/assets/models/README.md` `titles/_fixtures/mini/assets/models/box-back.webp` `titles/_fixtures/mini/assets/models/box-front.webp` `titles/_fixtures/mini/assets/models/box.glb` `tools/assets/make_fixture_model.py` `tools/assets/model.sh` | generations=2, identical=1, fixture_bytes=1744, triangles=12, vertices=24, hotspots=2 | 4 | 1 |
| P24.09 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelLoader.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/ModelPreflight.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeModel.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/ModelLoaderTest.kt` | loader_tests=10, cancellation_stages=4 | 4 | — |
| P24.10 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/TextureChoiceTest.kt` | texture_tests=4, es3_bytes=699076, bc3_bytes=436960, malformed_rejected=6 | 4 | — |
| P24.11 · waiting | `render/scene3d/src/main/assets/ground.filamat` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/StudioLight.kt` `tools/assets/ground.mat` | light_tests=2 | 4 | 1 |
| P24.12 · waiting | `render/scene3d/src/main/assets/rigs/README.md` `render/scene3d/src/main/assets/rigs/desk.ktx` `render/scene3d/src/main/assets/rigs/night.ktx` `render/scene3d/src/main/assets/rigs/office.ktx` `tools/assets/make_rig.sh` | rigs=3, raw_bytes=388108, sources=3, licenses=3 | 4 | 1 |
| P24.13 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/camera/OrbitCamera.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/OrbitCameraTest.kt` | orbit_tests=5 | 1 | 2 |
| P24.14 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/host/PointerInput.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/host/ViewerGestures.kt` | gesture_tests=5 | 1 | 2 |
| P24.15 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/FilamentScene3d.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeRenderer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/NativeViewer.kt` `render/scene3d/src/main/kotlin/studio/render/scene3d/pick/Picker.kt` | hotspot_tests=4 | 1 | 2 |
| P24.16 · waiting | — | quality_tests=2 | 1 | — |
| P24.17 · waiting | `app/src/hub/kotlin/studio/app/HubBridge.kt` `app/src/main/kotlin/studio/app/RootScreen.kt` `apps/evidence/build.gradle.kts` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectBinding.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectQuestions.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectSession.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/ObjectViewerState.kt` `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/SessionHotspots.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectBindingTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectQuestionsTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt` `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerTest.kt` `apps/evidence/src/test/snapshots/ObjectViewer-answer-w360dp-h640dp-night-1.0.png` `apps/evidence/src/test/snapshots/ObjectViewer-loading-w360dp-h640dp-night-1.0.png` `apps/evidence/src/test/snapshots/ObjectViewer-showing-w360dp-h640dp-night-1.0.png` `platform/src/main/kotlin/studio/platform/Settings.kt` `platform/src/test/kotlin/studio/platform/SettingsStoreTest.kt` `ui/hub/src/main/kotlin/studio/ui/hub/SettingsScreen.kt` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-night-1.0.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-night-1.3.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-notnight-1.0.png` `ui/hub/src/test/snapshots/settings-w412dp-h1420dp-notnight-1.3.png` | viewer_tests=5, viewer_state_tests=4, binding_tests=2, scope_tests=2, shot_tests=5, captures=3, robot_routes=5, saved_hash_differences=0 | 1 | 2 |
| P24.18 · waiting | `apps/evidence/src/main/kotlin/studio/apps/evidence/object/StillPages.kt` | stills_tests=2, swipe_tests=3, session_tests=7, saved_setting_tests=3, setting_captures=4 | 1 | 2 |
| P24.19 · waiting | — | accounting_tests=6, cycles=50 | 1 | — |
| P24.20 · waiting | `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Faults.kt` `render/scene3d/src/test/kotlin/studio/render/scene3d/FaultMatrixTest.kt` | fault_tests=4, injected_faults=10 | 1 | — |
| P24.21 · waiting | `app/build.gradle.kts` `build-logic/convention/src/main/kotlin/SizeReportTask.kt` `build-logic/convention/src/main/kotlin/studio/build/NativeReport.kt` `config/native-allow.txt` `docs/size.md` | native_checks=6, packaged=8, minimum_alignment=16384, arm64_delta=3181883, arm32_delta=2877676, arm64_room=3318117 | 1 | — |
| P24.22 · waiting | `apps/evidence/src/main/kotlin/studio/apps/evidence/objectviewer/ObjectA11y.kt` | accessibility_tests=2, actions=7 | 1 | 2 |
| P24.23 · pending-device | `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentLifecycleTest.kt` `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentRenderTest.kt` `tools/device/test-3d.sh` | android_test_suites=2, phones=0 | 1 | 2 |
| P24.24 · pending-device | `benchmark/src/androidTest/kotlin/studio/benchmark/ViewerBenchmark.kt` `render/scene3d/src/benchmark/AndroidManifest.xml` `render/scene3d/src/benchmark/kotlin/studio/render/scene3d/fixture/ViewerActivity.kt` `tools/device/bench-3d.sh` | benchmark_compiles=1, phones=0 | 1 | 2 |

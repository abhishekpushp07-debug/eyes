# Session E: Phases 23 and 24, branch `studio/e-23-24`

Edition 2, 24 December 2026, 22:30 (India). What holds for everybody is in `ORDERS.md`; this page holds only for you.

You are E if you worked on Phases 8 to 13 and your chat began with the GitHub address. Those phases belong to Session B alone; your copy is safe on `backup/b-copy`. Your branch stands on D's state of 20:47 and on B. As soon as D has pushed its joined state (it will hold C), merge `studio/d-20-25`, and not C yourself. In `engine/src/main/kotlin/studio/engine/session/` the version of C counts: it understands both ways of calling `Intent.View`, so your `SessionCommand.kt` and `RestoreView` go. Your 38 new lines in `MountedControlsTest` are good: bring them along. Session D wrote a part of these phases already: look first, then write what is missing.

| Worker | Part |
|---|---|
| 1, lead | The merges, P23.01 to P23.12 (sound and vibration), then all marks and the gates in order |
| 2 | P23.13 to P23.24 (light, glass, faults in the signal, frames) |
| 3 | P24.01 to P24.12 (the 3D engine, models, light) |
| 4 | P24.13 to P24.24 (camera, touch, the object viewer) |

Stay inside `render/fx`, `render/scene3d`, `media`, `platform` and the files that these two phases name. 49 of them are on no branch yet under these names:

- P23.03 (Sound as title data): `script/compiler/src/main/kotlin/studio/script/compiler/bind/SoundsBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SoundsBindingTest.kt`, `titles/tareekh/sounds.toml`, `titles/_template/sounds.toml`
- P23.04 (A default cue set, generated): `tools/assets/tones.py`
- P23.06 (Tension: one number the whole phone listens to): `media/src/main/kotlin/studio/media/tension/TensionState.kt`, `media/src/test/kotlin/studio/media/TensionStateTest.kt`
- P23.08 (Sound and vibration settings): `ui/hub/src/main/kotlin/studio/ui/hub/settings/SoundSettings.kt`, `ui/hub/src/test/kotlin/studio/ui/hub/SoundSettingsTest.kt`, `ui/hub/src/test/kotlin/studio/ui/hub/SoundSettingsShotsTest.kt`
- P23.10 (A pulse at the top of the curve): `media/src/main/kotlin/studio/media/haptics/Heartbeat.kt`, `media/src/test/kotlin/studio/media/HeartbeatTest.kt`
- P23.13 (The effect contract): `render/fx/src/main/kotlin/studio/render/fx/Fx.kt`, `render/fx/src/main/kotlin/studio/render/fx/FxRegistry.kt`, `render/fx/src/main/kotlin/studio/render/fx/FxLocal.kt`, `render/fx/src/test/kotlin/studio/render/fx/FxRegistryTest.kt`
- P23.14 (The grade: vignette and grain): `render/fx/src/main/kotlin/studio/render/fx/grade/TensionGrade.kt`, `render/fx/src/main/kotlin/studio/render/fx/grade/grade.agsl`, `render/fx/src/test/kotlin/studio/render/fx/TensionGradeTest.kt`, `render/fx/src/test/kotlin/studio/render/fx/TensionGradeShotsTest.kt`
- P23.15 (Glass, for real): `ui/kit/src/test/kotlin/studio/ui/kit/GlassShotsTest.kt`
- P23.16 (Depth in a photograph): `render/fx/src/main/kotlin/studio/render/fx/depth/parallax.agsl`
- P23.18 (A fault in the signal): `render/fx/src/main/kotlin/studio/render/fx/fault/Glitch.kt`, `render/fx/src/main/kotlin/studio/render/fx/fault/Shake.kt`, `render/fx/src/main/kotlin/studio/render/fx/fault/glitch.agsl`
- P23.20 (The governor): `render/fx/src/main/kotlin/studio/render/fx/governor/Governor.kt`, `render/fx/src/test/kotlin/studio/render/fx/GovernorTest.kt`
- P23.22 (Effects that harm no one): `render/fx/src/main/kotlin/studio/render/fx/Safety.kt`, `render/fx/src/test/kotlin/studio/render/fx/FxSafetyTest.kt`
- P23.23 (Episode 1, scored): `app/src/test/kotlin/studio/app/E1StagingTest.kt`
- P23.24 (Everything on, measured): `benchmark/src/androidTest/kotlin/studio/benchmark/EffectsBenchmark.kt`, `tools/device/bench-effects.sh`
- P24.02 (The seam: a 3D contract with no renderer in it): `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Viewer3d.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/api/ModelRef.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/fake/FakeScene3d.kt`, `render/scene3d/src/test/kotlin/studio/render/scene3d/FakeScene3dTest.kt`
- P24.04 (A surface inside Compose): `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt`
- P24.08 (Preparing models, and a test object): `tools/assets/model.sh`, `tools/assets/make_fixture_model.py`
- P24.12 (Making light rigs): `tools/assets/make_rig.sh`
- P24.17 (The object viewer): `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerTest.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt`
- P24.23 (The real renderer, tested where it can run): `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentRenderTest.kt`, `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentLifecycleTest.kt`, `tools/device/test-3d.sh`
- P24.24 (The viewer on a device): `benchmark/src/androidTest/kotlin/studio/benchmark/ViewerBenchmark.kt`, `tools/device/bench-3d.sh`

When both phases are built, tested and pushed, write: PHASE 24 FINISHED.

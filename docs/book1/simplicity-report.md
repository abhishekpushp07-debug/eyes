# Simplicity review · integration inventory

The snapshot at `b8cd7595` contains 225,792 Kotlin lines in 25 module paths. Of these, 106,038 belong to the production source sets. This preparatory pass changed the review tool and the decisions. Both columns use the same source revision. The 683 reference images are untouched by this pass. The final joined run will check them against the app.

The only file over 300 lines is `CheckPurityTask.kt` at 309. Keep its source scanner with the Android import policy. The two share position tracking for diagnostics, including comments and string templates. No scanned block or expression function exceeded 60 lines.

Run `python3 tools/loc_report.py --seam PhoneHost --seam AppPlugin --seam SurfacePlugin --seam Fx`. Add `--coverage` with the relative path of an aggregate XML report from the same gate. Until that report exists, unexecuted branches are unknown. A missed line inside a multi-line branch needs source review.

| Module | Before | After | Production |
| --- | ---: | ---: | ---: |
| `app` | 15,825 | 15,825 | 5,442 |
| `apps/chat` | 45,787 | 45,787 | 19,106 |
| `apps/evidence` | 10,505 | 10,505 | 4,417 |
| `apps/files` | 4,295 | 4,295 | 2,218 |
| `apps/ledger` | 2,414 | 2,414 | 1,693 |
| `benchmark` | 767 | 767 | 67 |
| `build-logic` | 203 | 203 | 203 |
| `build-logic/convention` | 4,769 | 4,769 | 3,889 |
| `engine` | 33,897 | 33,897 | 14,694 |
| `kernel` | 2,580 | 2,580 | 1,416 |
| `media` | 5,940 | 5,940 | 3,246 |
| `platform` | 2,319 | 2,319 | 1,359 |
| `render/fx` | 1,926 | 1,926 | 1,048 |
| `render/scene3d` | 5,943 | 5,943 | 3,677 |
| `script/cli` | 3,453 | 3,453 | 2,092 |
| `script/compiler` | 22,102 | 22,102 | 11,833 |
| `script/model` | 6,064 | 6,064 | 4,110 |
| `sim` | 6,803 | 6,803 | 3,169 |
| `surfaces` | 16,825 | 16,825 | 6,729 |
| `testkit` | 1,036 | 1,036 | 660 |
| `ui/hub` | 1,387 | 1,387 | 954 |
| `ui/kit` | 6,381 | 6,381 | 2,831 |
| `ui/phone` | 22,224 | 22,224 | 9,621 |
| `ui/settings` | 651 | 651 | 368 |
| `ui/testkit` | 1,696 | 1,696 | 1,196 |

## Interface review

The name scan found 33 candidates with one named implementation. Anonymous objects and delegation need manual review.

| Interface | Implementation | Decision |
| --- | --- | --- |
| `ArgumentOffers` | `ArgumentLinks` | Retain the adapter between argument offers and phone navigation. |
| `BedTrack` | `Track` | Retain the audio track boundary used to test loop transitions without hardware. |
| `BubbleCanvas` | `DrawTarget` | Retain the drawing boundary for the chat renderer. |
| `ChatImageErrors` | `BoundImages` | Retain the chat contract for image loading failures. |
| `ChatLoopAssets` | `BoundImages` | Retain the chat contract for title-specific loop assets. |
| `ClipTransport` | `ExoClipTransport` | Retain the playback boundary for substituting the player during tests. |
| `CueOutput` | `AndroidCues` | Retain the Android audio output boundary. |
| `CueTarget` | `Feedback` | Retain the delivery boundary between session cues and app feedback. |
| `Director` | `RevealLoop` | Keep reveal control separate from session persistence so the virtual clock can drive the same loop as the phone. |
| `EngineDriver` | `ProcessEngine` | Retain the renderer lifecycle boundary exercised by EngineHolderTest. |
| `FaultSink` | `NativeViewer` | Retain fault injection and fallback routing exercised by FaultMatrixTest. |
| `FileSearch` | `BoundFileSearch` | Keep the selector that returns file identities and first matching line numbers without granting the UI storage access. |
| `FileSpace` | `AndroidFileSpace` | Retain the hardware storage check exercised by AndroidFileSpaceTest. |
| `FrameClock` | `AndroidClock` | Retain the deterministic clock boundary exercised by RenderLoopTest. |
| `GestureTarget` | `SurfaceTarget` | Retain the motion adapter exercised by ViewerGesturesTest. |
| `GraphPorts` | `AndroidPorts` | Keep the platform adapter separate from the composition root. |
| `GroupWords` | `GroupLexicon` | Retain the localized group language contract. |
| `HapticRequest` | `Channel` | Keep the hardware request channel separate from pattern selection. |
| `HubSource` | `HubBridge` | The hub loads a catalog and requests resets through this boundary. Only the host can commit them. |
| `LoopBudget` | `SessionLoops` | Keep the session loop limit outside individual message cells. |
| `MediaBodyServices` | `InstalledBodies` | Retain the chat row adapter that selects the installed body renderer and its fallback. |
| `ModelDriver` | `NativeModel` | Retain the loader boundary exercised by ModelLoaderTest. |
| `NotebookReader` | `BoundNotebookReader` | Keep bookmark writes and signed-page reads behind the selector so the UI cannot edit session state directly. |
| `PackCodec` | `CanonicalGzip` | Retain the versioned binary format boundary. |
| `PhoneSearch` | `BoundPhoneSearch` | Retain title-scoped search binding outside the phone UI. |
| `ProofPresentation` | `InstalledProof` | Retain the boundary between proof state and the installed evidence UI. |
| `Sleeper` | `ClockSleeper` | Retain the controllable delay boundary for virtual-time runs. |
| `Stages` | `EmptyStages` | Keep the diagnostic pipeline in compileWith. CompilerShapeTest proves the empty implementation cannot emit a playable pack. |
| `SurfaceDriver` | `NativeRenderer` | Retain swap-chain lifecycle isolation exercised by SwapChainOwnerTest. |
| `SystemNotifier` | `NoOpSystemNotifier` | Retain the deliberate no-op notification policy for offline play. |
| `Tilt` | `SensorTilt` | Retain sensor isolation for the still-image fallback. |
| `TomlSource` | `ParsedToml` | Keep parsed values and one-based source positions together so a type error can identify its field. |
| `VisibleSurface` | `FilamentSurface` | Retain the projection boundary exercised by HotspotMathTest. |

## Public declarations

The [review list](simplicity-review.csv) covers all 267 candidates in this snapshot. It records a reason for every proposed decision. Blank caller cells mean that no separate same-module source file was confirmed. Registered Android components, Gradle entry points, same-file uses and binary compatibility members have an explanation in the last column. Visibility and removal recommendations still need confirmation against the final joined sources and any public API obligations.

The scanner checks names with explicit `public` in main, hub, solo and release sources against Kotlin references in other modules, including tests and benchmarks. It groups same-file overloads. Implicit visibility, constructors, reflection, operators called through syntax and unrelated names can affect the result. A candidate alone cannot justify removing a declaration.

All 14 tool tests passed. With the old matching rule the interface keyword hid the real name of a functional interface, and abstract classes and operator methods were omitted. Reverting the fixes separately broke the expected cases. The historical pass at `924d04dd` covered 195,721 lines and 667 images.

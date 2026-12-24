# Simplicity review · working inventory

At `924d04dd` the inventory covered 195,721 Kotlin lines across 24 module paths. The production subset contains 98,476 lines. This pass only changed review tooling. Both columns therefore use the same source revision. Refresh them after the remaining integrations.

The scanner found one file over 300 lines and zero block or expression functions over 60 lines. Keep the 309-line `CheckPurityTask.kt` intact for the build owner to review with the boundary policy. No source changes in this pass. The 667 tracked reference images have zero local differences. The whole gate and fresh coverage are outstanding.

Run `python3 tools/loc_report.py --seam PhoneHost --seam AppPlugin --seam SurfacePlugin --seam Fx`. Add `--coverage` with the relative path of an aggregate XML report from the same gate. Until that report exists, unexecuted branches are unknown. A missed line inside a multi-line branch needs source review.

| Module | Before | After | Production |
| --- | ---: | ---: | ---: |
| `app` | 10,351 | 10,351 | 4,925 |
| `apps/chat` | 38,887 | 38,887 | 17,652 |
| `apps/evidence` | 9,329 | 9,329 | 4,090 |
| `apps/files` | 3,858 | 3,858 | 1,995 |
| `apps/ledger` | 2,413 | 2,413 | 1,693 |
| `benchmark` | 766 | 766 | 67 |
| `build-logic` | 17 | 17 | 17 |
| `build-logic/convention` | 4,278 | 4,278 | 3,565 |
| `engine` | 29,213 | 29,213 | 13,235 |
| `kernel` | 2,580 | 2,580 | 1,416 |
| `media` | 5,885 | 5,885 | 3,197 |
| `platform` | 2,194 | 2,194 | 1,302 |
| `render/fx` | 1,926 | 1,926 | 1,048 |
| `render/scene3d` | 5,951 | 5,951 | 3,685 |
| `script/cli` | 2,494 | 2,494 | 1,629 |
| `script/compiler` | 21,174 | 21,174 | 11,681 |
| `script/model` | 5,581 | 5,581 | 3,811 |
| `sim` | 5,941 | 5,941 | 2,911 |
| `surfaces` | 13,660 | 13,660 | 6,222 |
| `testkit` | 1,036 | 1,036 | 660 |
| `ui/hub` | 1,839 | 1,839 | 1,288 |
| `ui/kit` | 5,401 | 5,401 | 2,451 |
| `ui/phone` | 19,449 | 19,449 | 8,938 |
| `ui/testkit` | 1,498 | 1,498 | 998 |

## Interface review

The name scan found 32 candidates with one named implementation. Anonymous objects and delegation need manual review.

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
| `Director` | `RevealLoop` | Keep the engine reveal contract until the director repair reaches E. |
| `EngineDriver` | `ProcessEngine` | Retain the renderer lifecycle boundary exercised by EngineHolderTest. |
| `FaultSink` | `NativeViewer` | Retain fault injection and fallback routing exercised by FaultMatrixTest. |
| `FileSearch` | `BoundFileSearch` | Keep the file search boundary while C joins its installed screen. |
| `FileSpace` | `AndroidFileSpace` | Retain the hardware storage check exercised by AndroidFileSpaceTest. |
| `FrameClock` | `AndroidClock` | Retain the deterministic clock boundary exercised by RenderLoopTest. |
| `GestureTarget` | `SurfaceTarget` | Retain the motion adapter exercised by ViewerGesturesTest. |
| `GraphPorts` | `AndroidPorts` | Keep the platform adapter separate from the composition root. |
| `GroupWords` | `GroupLexicon` | Retain the localized group language contract. |
| `HapticRequest` | `Channel` | Keep the hardware request channel separate from pattern selection. |
| `HubSource` | `HubBridge` | Retain the hub bridge while the two-title journey is checked. |
| `LoopBudget` | `SessionLoops` | Keep the session loop limit outside individual message cells. |
| `ModelDriver` | `NativeModel` | Retain the loader boundary exercised by ModelLoaderTest. |
| `NotebookReader` | `BoundNotebookReader` | Retain the notebook adapter until the second title proves the no-notebook path. |
| `PackCodec` | `CanonicalGzip` | Retain the versioned binary format boundary. |
| `PhoneSearch` | `BoundPhoneSearch` | Retain title-scoped search binding outside the phone UI. |
| `ProofPresentation` | `InstalledProof` | Retain the boundary between proof state and the installed evidence UI. |
| `Sleeper` | `ClockSleeper` | Retain the controllable delay boundary for virtual-time runs. |
| `Stages` | `EmptyStages` | Review the default compiler hooks with their owner before removing the empty implementation. |
| `SurfaceDriver` | `NativeRenderer` | Retain swap-chain lifecycle isolation exercised by SwapChainOwnerTest. |
| `SystemNotifier` | `NoOpSystemNotifier` | Retain the deliberate no-op notification policy for offline play. |
| `Tilt` | `SensorTilt` | Retain sensor isolation for the still-image fallback. |
| `TomlSource` | `ParsedToml` | Keep the parser boundary while file formats are reviewed. |
| `VisibleSurface` | `FilamentSurface` | Retain the projection boundary exercised by HotspotMathTest. |

## Public declarations

The initial scan only checked main-source references. Accounting for flavor, test and benchmark callers leaves 262 candidates. The [review list](simplicity-review.csv) records one disposition per identifier. A matching name is a lead for inspection. It does not prove call reachability. Changes to code owned by other phases stay with the owning session.

Ten tool tests passed. Removing expression-body detection made the multiline regression fail. Independent review restored the original nine tests. The tenth checks extension overloads.

# Phase 24 checkpoint

## Measured on the D branch

0 complete and 25 blocked. The scoped checks passed
73 JVM cases and 0 Python cases. The counts exclude unrelated regressions
and private staging checks. See the named test classes below.

| Pocket | Status | Verified cases | Test classes |
| --- | --- | ---: | --- |
| P24.01 | blocked | 0 | — |
| P24.02 | blocked | 0 | — |
| P24.03 | blocked | 7 | EngineHolderTest |
| P24.04 | blocked | 2 | SwapChainOwnerTest |
| P24.05 | blocked | 3 | RenderLoopTest |
| P24.06 | blocked | 8 | GlbInspectorTest, ImageHeaderTest |
| P24.07 | blocked | 4 | ModelBindingTest |
| P24.08 | blocked | 0 | — |
| P24.09 | blocked | 9 | ModelLoaderTest |
| P24.10 | blocked | 3 | TextureChoiceTest |
| P24.11 | blocked | 2 | LightRigTest |
| P24.12 | blocked | 0 | — |
| P24.13 | blocked | 4 | OrbitCameraTest |
| P24.14 | blocked | 5 | ViewerGesturesTest |
| P24.15 | blocked | 4 | HotspotMathTest |
| P24.16 | blocked | 2 | QualityTest |
| P24.17 | blocked | 4 | ObjectViewerStateTest |
| P24.18 | blocked | 2 | StillsViewerTest |
| P24.19 | blocked | 6 | AccountingTest |
| P24.20 | blocked | 3 | FaultMatrixTest |
| P24.21 | blocked | 3 | NativeReportTest |
| P24.22 | blocked | 2 | ObjectA11yTest |
| P24.23 | blocked | 0 | — |
| P24.24 | blocked | 0 | — |
| P24.25 | blocked | 0 | — |

## Pending

Rendering policies can be exercised without a GPU. Native rendering, packaged download deltas, device output and the approved model inventory remain unverified.

Device obligations are still open for P24.23, P24.24, P24.25.
No phase closure gate ran. For each open item, see its matching file in `docs/blockers/`.

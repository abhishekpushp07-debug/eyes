# Phase 23 checkpoint

## Measured on the D branch

0 complete and 25 blocked. The scoped checks passed
27 JVM cases and 0 Python cases. The counts exclude unrelated regressions
and private staging checks. See the named test classes below.

| Pocket | Status | Verified cases | Test classes |
| --- | --- | ---: | --- |
| P23.01 | blocked | 3 | AudioEngineTest |
| P23.02 | blocked | 2 | CuePoolTest |
| P23.03 | blocked | 0 | — |
| P23.04 | blocked | 0 | — |
| P23.05 | blocked | 2 | BedPlayerTest |
| P23.06 | blocked | 0 | — |
| P23.07 | blocked | 4 | FocusPolicyTest |
| P23.08 | blocked | 0 | — |
| P23.09 | blocked | 4 | HapticPlayerTest |
| P23.10 | blocked | 0 | — |
| P23.11 | blocked | 2 | CueRouterTest |
| P23.12 | blocked | 1 | DeviceTierProbeTest |
| P23.13 | blocked | 0 | — |
| P23.14 | blocked | 0 | — |
| P23.15 | blocked | 2 | GlassImplTest |
| P23.16 | blocked | 1 | DepthParallaxTest |
| P23.17 | blocked | 2 | TiltSourceTest |
| P23.18 | blocked | 0 | — |
| P23.19 | blocked | 2 | FrameWatchTest |
| P23.20 | blocked | 0 | — |
| P23.21 | blocked | 1 | FrameRateIntentTest |
| P23.22 | blocked | 0 | — |
| P23.23 | blocked | 0 | — |
| P23.24 | blocked | 1 | EffectsBudgetTest |
| P23.25 | blocked | 0 | — |

## Pending

The local audio and motion policies need real output adapters and integrated lifecycle events. Decoded and package sizes, frame traces and the final sound inventory remain unmeasured.

Device obligations are still open for P23.24, P23.25.
No phase closure gate ran. For each open item, see its matching file in `docs/blockers/`.

# P47.12 · Governor V2

Isolated JVM draft. From an extracted checkpoint with existing Kotlin 2.5.0, JUnit 4.13.2
and supporting jars, JDK 17+ and a fresh output path, run the following. In a checkout
prefix K/ with proposals/book2/. Supply Governor.kt from the technical reference
5318a2bce38e7d2a08aaed51390d89613e977155.

```bash
bash K/P47.12/run.sh lib build-governor render/fx/src/main/kotlin/studio/render/fx/governor/Governor.kt
```

Three tests include 40 synthetic sequences. Each trace gives the expected startup allowance
and each successive sample. The runner uses P23.20 Allowance and P47.05 PressureLevel,
projecting just the platform tier, saver rule, thermal type and old UI labels.

| Level | Start | P23.20 additions | Model scale % | Stream Hz | Meter Hz | Backdrop side % |
| ---: | --- | --- | ---: | ---: | ---: | ---: |
| 0 | Lite | Solid surfaces, gradient, stills | 0 | 0 | 0 | 50 |
| 1 | Floor | Shader vignette and idle permission | 60 | 10 | 5 | 50 |
| 2 | | Glass blur | 70 | 15 | 10 | 75 |
| 3 | Mid | Depth | 85 | 30 | 15 | 100 |
| 4 | Reference | Grain | 100 | 60 | 30 | 100 |

Proposed upper limits for optional drawing only. Stop reactions first on a reduction.
Zero Hz keeps static views with event updates. Preserve captions, timing, information
and all interaction. Model numbers are advisory only. Keep 2D stills and level 0 playable.
No renderer or asset is created here.

Supply complete observations every 500 ms and on changes on a serialized monotonic
foreground clock. Include every gesture, release and discrete touch. Even navigation
waits 500 ms after lift. Over 8% jank for 3 s sheds one step. Any memory pressure or
throttling requests an immediate step, then one per 3 s while sustained. Queued stress
survives a gesture. Normal heat, clear memory and at most 8% jank for 30 s restore one
step. Absent heat uses frame trend. Each step restarts the relevant window.

Saver derives a new ceiling from the original base each time. A change restarts clean
time. A lower ceiling converges one step per safe sample, including Mid to Floor in two.
Use the stricter P47.03 Lite screen policy at entry even during convergence. Keep P47.05
hard-limit safe points independent. Pass stepsLost to P37.16 on updates including while
closed. Its separate minute and fresh-open rules still apply.

Android signal and lifecycle wiring, counters, actual drawing, H1 best-effort trim under
the cache lock, J2 complete independent exit histories and device measurements remain
open. Preserve P25.25, Book 1 GO, immutable approved P26.01, P42.25 GO, CAST-01 and
LOG_ROW. No integration or acceptance claim.

**P66.03 The glass** | `b64953e20` | a robot can only press what a finger could reach
- What is covered, disabled or off the screen is never pressable: `GlassTest` 1. The season passes through it: `WalkTest` 1; the old hand's tests stand unchanged (`SeasonUiSmokeTest`). In `:app` whole on 27e6076f8: 464 tests, 0 failed.
- Breaks by the lead of this crew, who built none of it, on 59a2a032c: a thing under a sheet counts as free, a disabled one, one below the edge: 3 of 3 red in `GlassTest`.
- Who calls it: `WalkStage`, so every walk; it is test code and not in the app.
- Finds nothing: it stops and says which thing is missing and what the glass shows instead.
- 360 x 568: the sizes of a walk are P66.12; `SearchKeptTest` walks at 360 x 568.
- Did not run: a phone (P66.22).

# S12 breaks S07, Phase 59 · stopped by the CTO at 20:34 UTC, 30 December

Seen on d131672a5. Nothing ran yet on d1121ba78, the commit S07 named.

| Pocket | Breaks run | Noticed | Stayed green |
|---|---|---|---|
| P59.08 | 4 of S07's 13 | 4 | 0 |
| P59.19 | 11 | 9 | 2 |
| P59.21 | 9 | 9 | 0 |

**Stayed green, P59.19**, both guards stand on d1121ba78 too:
1. `surfaces/.../paper/TornTable.kt:179`, `if (!hand.holds) table.drag(..)` always drags. He would see: two more fingers turn a piece he is holding and push it out of his hand. Shown only together with break 2.
   Missing test: one finger holds, two more push and turn, the piece stays.
2. `surfaces/.../paper/TornSurface.kt:120`, `if (hand.holds) return` taken out of `hands()`. A probe tapped "Lay it" with a second finger and nothing changed: not explained, perhaps a second guard, perhaps the tap never arrived.

**Read, not run:**
- P59.05 `Targets.kt`, `VERDICTS`: surplus marks are tried only with the word "same". Without "apart" in the set `PaperTargetsTest` probably stays green, and whoever lays down every mark and says "two hands" gets a miss.
- P59.05 `provenBy`: its two guards are tested only together. `Papers.kt`, `owed`: no test with two answers of the same word that need different numbers of marks.
- P59.22: no app test names `P59Wiring`, `LocalPaperPictures` or `LocalHandTilt`.

**Open, in the order of S07:** P59.08 (nine breaks, and one picture in two `[[art]]` blocks), P59.05 with the three above, P59.11 and .12. Then a test for green break 1. P59.14 to .21 wait for the commit that S07 names.
`s3.py` and `s4.py` are lists of breaks for .13 to .18, .20, .22 and .23, never run; `drafts/` are tests, never compiled. The relief tests need `libegl1`.

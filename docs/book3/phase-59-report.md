# Phase 59 · Paper as an object · report

State: not finished. The walk (P59.24), the last break checks and the gate itself are open. Numbers below were measured on this branch.

## What is there

- Every paper in Files can be lifted: turned under a low lamp and held to the light, with or without a question.
- Six questions about paper, all forms of the one tool `compare`: same hand, same machine, what is pressed in, what lies inside, which piece fits, what is
  covered. No new tool kind and no new target.
- One lamp for all phones. `PaperRelief.shown(lamp)` decides what can be read; shader and three stills only draw it.
- A page is drawn from the same numbers the player compares. The compiler works out the answer from the two sheets; no answer is typed by hand.
- Three drawing tools for the makers of a title: a hand by numbers, a pressed sheet, layers in the light (`tools/assets/paper`).

## The exit gate

| Point | State | Proof |
|---|---|---|
| 1 two hands from three traits, by the robot and by the interface | green | `PaperTitleTest` (robot, 4 of 4), `HandSurfaceTest`, `PaperReaderTest` |
| 2 a torn page is fitted and gives its pin | green | `TornHandsTest` (real fingers), `TornPoseTest`; `PaperTitleTest`: the right road holds the pin of the fit, the wrong road does not |
| 3 lit page and stills answer alike in every tier | green | `PaperTableTest`, `DentTouchTest` reads the pixels on both roads, `test_relief.py` measures every side |
| 4 every tool to its right answer by the screen reader's actions alone | green | `PaperReaderTest`, six forms |
| 5 a pack without "papers" is unchanged | green | all 43 files of seven titles, compiled with joined 96d7562e8 and with c5a1e23d9: equal byte for byte |

## Measured

- Two of forty papers are in the hand in 6.5 ms (median of 30, limit 100 ms, `PapersBudgetTest`).
- 2,739 tests of twelve modules at c5a1e23d9: 3 red, the same 3 on joined without us.
- Whole letters: 23 words in four scripts are split alike by Java 21 and by ICU 74.

## What the checks changed

- AUDIT-2 confirmed seven pockets and found 21 things. All are mended, each with a test that turns red without the repair. The worst: a torn piece could be pushed over the other one and then fitted; Hindi words
  fell apart on a typed page and under a bar; a letter creased both ways drew lines through the air.
- Found while mending: deep teeth and a steep turn would have crashed the torn page; with the lower piece held, a true half showed a gap; a paragraph broke the line
  gap of its machine, which is the very thing the player compares.

## What waits

- For a phone: the speed of the shader on the weak phone, and how the lamp feels in a hand (P59.09, P59.11, P59.12).
- For real handwriting: the two hands of the fixture are drawn by numbers.
- For S06: the patch `docs/book3/hand/s07-files.patch`, which shows a machine's habits in the reader and puts "Lift" at the foot of every page.
- For S02: after three misses a paper table offers no list, because `ToolKinds` counts none for `compare`.

# Phase 59 · Paper as an object · report

State on 30 December 2026: every pocket up to P59.23 is built. The second walk (P59.24) and the gate itself (P59.25) are **open**. Numbers below were measured on this computer, which has no phone attached.
What nobody has run stands under "Open".

## What a player gets

- A paper can be lifted: turned under a low lamp and held to the light, with or without a question. The word "Lift" in the reader of Files comes with S06's patch (see Open).
- Six questions about paper, all of them forms of the one tool `compare`: same hand, same machine, what is pressed in, what lies inside, which piece fits, what is
  covered. No new tool kind and no new target.
- One lamp for all phones. `PaperRelief.shown(lamp)` decides what can be read; the shader and the three stills only draw it.
- A page is drawn from the same numbers the player compares. The compiler works out the right places from the two sheets; nobody types them.
- A wrong verdict leaves everything on the table, and the phone says the writer's line. The table stands after Back, the settings, the library, an hour away, a turned phone
  and the end of the app, on every evening (`ToolRoadsTest`, `ToolMemoryTest`; decision 133).
- For the makers of a title: a hand by numbers, a pressed sheet, layers in the light (`tools/assets/paper`), and one page, `docs/bindings/papers.md`.

## The exit gate

| Point | State | Proof |
|---|---|---|
| 1 two hands from three traits, by the robot and by the interface | green | `PaperTitleTest` (robot), `HandSurfaceTest`, `PaperReaderTest` |
| 2 a torn page is fitted and gives its pin | green | `TornHandsTest` (real fingers), `TornPoseTest`; `PaperTitleTest`: the right road holds the pin of the fit, the wrong road does not |
| 3 lit page and stills answer alike in every tier | green | `PaperTableTest`, `DentTouchTest` reads the pixels on both roads, `test_relief.py` measures every side |
| 4 every tool to its right answer by the screen reader's actions alone | green | `PaperReaderTest`, six forms |
| 5 a pack without "papers" is unchanged | green | all 43 files of seven titles, compiled with joined 96d7562e8 and with c5a1e23d9, are equal byte for byte; on round nine the picture fix changed the two files of the paper fixture and none of the other 119 |

## What this report promised and what was not true

- Until 30 December it said here: "Turned, or put away and opened again, the table is as it was." That was read off a test of the tool alone. In the app his table was
  empty after Back, the settings, the library, an hour away and a new start, and after a wrong verdict that he might try again. Mended by c88819646 and 179017e38
  (`ToolMemory`), broken once by S02, who found three more roads on which it was lost. All of them are tests now.
- That nothing on the paper tables is drawn and yet hidden from the phone's own reader was never proved: the check behind it could not turn red (decision 128). S13 has
  mended it (1e48ef3cd); the paper tests run on the mended one next.

## Measured

| What | Number | Limit |
|---|---|---|
| Two of forty papers in the hand (`PapersBudgetTest`, median of 30) | 6.5 ms | 100 ms |
| Whole letters: words of four scripts that Java 21 and ICU 74 split alike | 23 of 23 | all |
| Pure modules on joined round eight with us | 2,018 tests, 0 red | 0 |

## What the checks changed

- AUDIT-2 confirmed seven pockets and found 21 things. All are mended, each with a test that turns red without the repair. The worst: a torn piece could be pushed over the
  other one and then fitted; Hindi words fell apart on a typed page and under a bar; a letter creased both ways drew lines through the air.
- Found while mending: deep teeth and a steep turn would have crashed the torn page; with the lower piece held, a true half showed a gap; a paragraph broke the line gap of its
  machine, which is the very thing the player compares.
- Somebody who had built none of it played the fixture twice, by eye and by ear (`phase-59-walk.md`): both ends reached, 13 hesitations. The three that no test could have
  found: photos that only `files.toml` names never came into the pack, a wrong verdict closed the tool without a word, and torn halves showed their writing without its first lines.
- Second readers broke the rules on purpose. Where a break stayed green, a test was added.

## Open

- **On a phone, never run:** how the lamp feels in a hand and the speed of the shader on the weak phone (P59.09, P59.11, P59.12).
- **For real handwriting:** the two hands of the fixture are drawn by numbers.
- **For S06:** `docs/book3/hand/s07-files.patch`, which shows a machine's habits in the reader and puts "Lift" at the foot of every page. Until then a paper is lifted only by its question.
- **For S02:** `docs/book3/wip/s07-question.patch`: the list of answers after three misses, and the right word on the button of a question.

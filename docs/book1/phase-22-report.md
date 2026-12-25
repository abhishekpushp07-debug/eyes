# Phase 22 progress

6 of 25 pockets are done. 19 await earlier marks and the hosted gate.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P22.13 | JVM#1=3 layouts at 3 widths with 8 blanks, SHOT#1=10 day page images |
| P22.14 | JVM#1=4 fill tests, SHOT#1=1 selected bank with 14 chips at 360dp and font scale 1.3 |
| P22.15 | JVM#1=3 signing checks, JVM#2=1 reflection walk from 4 public roots, hold=600 ms |
| P22.16 | 4 notebook images, 5 privacy and history tests and 4 mounted evidence tests |
| P22.17 | JVM#1=4 page choice checks and 1 mounted overlay test, taps=2, choices sent=1 |
| P22.18 | Episode 1 gave 2 cards, 1 flip and 0 replays on restore. The 2 first-frame tests caught an invisible card in static and reduced motion views. The reviewer confirmed 3 row and shelf images and 3 installed conversations. |

## Pack compatibility

P22.01 decoded and re-encoded the same 18,319-byte Episode 1 archive through the model before and after the target change (94378236 and 3e65b923). Both outputs matched the input byte for byte. All three SHA-256 values were `c251bb622f9fc02416213525910e3bd0c7518f688c7ebe8f6afda1380847c9ca`. The current episode also passed its own round trip. Later changes to bindings and structural hashes make that a separate check. The model now checks the minor version and exact round trip for both nested argument forms and a claim wrapping an open sequence. Disabling nested detection returned version 0 instead of 1. The engine retains the three matching and current-episode checks.

## Episode 1 routes

At the receipt repair in `b4bad303`, each mounted route matched the independent simulation after every committed input. The rows below record the final world hash. The later joined run also matched on all three routes.

| Route | Send | Choose | Present | Act | PinIt | Fill | Submit | Total | World hash |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Console | 17 | 11 | 3 | 1 | 1 | 1 | 2 | 36 | `7c079d26985a31f8de6dae3768ecdb0edde09cf48691d90f771210b30bcb8899` |
| Other spot | 16 | 11 | 2 | 1 | 1 | 1 | 1 | 33 | `8c2f0e5108c51c4c0e6d8b630c55fc4d4e7a08dd7a8cd346c878c6f95bce4027` |
| Voice note | 17 | 12 | 3 | 1 | 1 | 1 | 2 | 37 | `a1b0346ea73febadff203ea46e14a03b4f76faa0c4a915c0ef73d5d887606d11` |

## Coverage

Episode 1 has 18 choice bindings. All three proof questions have targets. The three tools cover the group information clock, the photograph comparison and message search. The clock shows the group record and uses its three authored options. Comparison and search use targets.

Episodes 2–6 remain playable through their option lists. Episode 5 has one route and wording override. It adds no tool or proof bindings. Their full bindings belong to Book 2.

The 52 Phase 22 reference images cover 20 comparisons, two document pairs, nine cross-examinations, 15 ledger views, three card conversations and three card rows or shelves. `ToolsTwoShotsTest` verifies 17 of these images across the conversation, picker and cross-examination board. The day page reflection check followed four public roots and found no path to a score.

## Before release

Episode 1 still needs the six photographs and one voice note in the production briefs. The owner can keep the neutral wording or suggest changes during the phone playtest. The title already supplies the name of the evidence app. The [wording list](../../script/model/src/main/kotlin/studio/script/model/Lexicons.kt) includes these prompts.

| When it appears | Key | Current wording |
| --- | --- | --- |
| Saving a clue | `evidence.save` | Save as evidence |
| Swiping a line outside the question | `proof.noChallenge` | Nothing to challenge here. |
| Picking a comparison | `compare.choose` | Choose an item |
| Confirming a spot | `compare.confirm` | Answer with this spot? |
| Closing the day | `ledger.commit` | Commit |

Divider timing is pending a physical device. The phase gate remains open.

## Remaining work

| Pocket | Work | Awaiting |
| --- | --- | --- |
| P22.01 | Two target forms an argument needs | P21.25 |
| P22.02 | The compare surface: one picture over another | P22.01 |
| P22.03 | Touching what changed | P22.02, P21.06 |
| P22.04 | Compare by choosing the second thing | P22.02 |
| P22.05 | Two papers, side by side | P22.04 |
| P22.06 | Binding a compare question | P22.01 |
| P22.07 | Comparing before the art exists | P22.03 |
| P22.08 | The cross-examination board | P22.01 |
| P22.09 | Evidence comes from the whole phone | P22.08, P21.06, P21.17 |
| P22.10 | Putting things in order | P22.08 |
| P22.11 | Binding a cross-examination | P22.01 |
| P22.12 | The mini title exercises every form | P22.06, P22.11 |
| P22.19 | Showing a gesture once | P22.02, P22.08, P21.04 |
| P22.20 | Misses, limits and the way back to the list | P22.03, P22.08, P21.08 |
| P22.21 | Episode 1, first notification to last line | P22.06, P21.22 |
| P22.22 | Goldens for the kit's second half | P22.02, P22.04, P22.08 |
| P22.23 | The second half for screen readers | P22.03, P22.08 |
| P22.24 | The divider on a device | P22.02 |
| P22.25 | Phase 22 gate | P22.21, P22.22, P22.23 |

The named source and test files are present. A waiting row can include individual results. It still needs its prerequisites and final review. Older notes in `docs/blockers` describe the pre-integration snapshot. Use the ledger for current status.

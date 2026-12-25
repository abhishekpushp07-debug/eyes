# Phase 22 report

The phase gate passed. 23 of 25 pockets are done. P22.24 and P22.25 need phone measurements.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P22.01 | JVM#1=4 argument tests, frozen Episode 1=18319 bytes, changed bytes=0 |
| P22.02 | JVM#1=3 state tests, 60 moves, 0 recompositions, SHOT#1=10 images in 2 themes |
| P22.03 | JVM#1=2 ring tests, submissions on outside tap=0 |
| P22.04 | JVM#1=4 picker cases, 1 unlisted miss, SHOT#1=4 picker references |
| P22.05 | 2 real page checks, 6 approved views, 5 aligned lines |
| P22.06 | JVM#1=3 comparison binding cases, later image hotspots=4 |
| P22.07 | JVM#1=1 policy and 4 presentation cases |
| P22.08 | JVM#1=4 board cases, 3 target forms, SHOT#1=9 board images |
| P22.09 | JVM#1=2 gathering cases, 7 link checks, 1 chat menu and 1 installed board test, story inputs=0 |
| P22.10 | JVM#1=2 ordering tests and 1 mounted gesture case |
| P22.11 | JVM#1=3 cross binding tests, mini claims=3 |
| P22.12 | 5 mini checks, 2 episodes, 0 failures |
| P22.13 | JVM#1=3 layouts at 3 widths with 8 blanks, SHOT#1=10 day page images |
| P22.14 | JVM#1=4 fill tests, SHOT#1=1 selected bank with 14 chips at 360dp and font scale 1.3 |
| P22.15 | JVM#1=3 signing checks, JVM#2=1 reflection walk from 4 public roots, hold=600 ms |
| P22.16 | 4 notebook images, 5 privacy and history tests and 4 mounted evidence tests |
| P22.17 | JVM#1=4 page choice checks and 1 mounted overlay test, taps=2, choices sent=1 |
| P22.18 | Episode 1 gave 2 cards, 1 flip and 0 replays on restore. The 2 first-frame tests caught an invisible card in static and reduced motion views. The reviewer confirmed 3 row and shelf images and 3 installed conversations. |
| P22.19 | JVM#1=4 coach tests, repeat visits showing the coach=0 |
| P22.20 | 3 miss policy checks, 2 local option checks, 0 failures |
| P22.21 | JVM#1=3 matching worlds, Send/Choose/Present/Act/PinIt/Fill/Submit, RIGHT=17/11/3/1/1/1/2, OTHER_SPOT=16/11/2/1/1/1/1, VOICE=17/12/3/1/1/1/2 |
| P22.22 | 17 ToolsTwoShotsTest references, 3 card conversations, 6 cross-examination views |
| P22.23 | JVM#1=6 semantic checks and 3 mounted journeys |
| P22.24 | Phone measurements pending. BUILD#1=1 comparison benchmark compiled, pinch=2.5 times, widths=5, DEV#1=pending-device |
| P22.25 | Phone measurements pending. BUILD#1=1 green gate at c9b6f2c4, 2394 passed, 0 failed, 0 skipped, DOC#1=3 matched worlds, 52 images and 0 exposed scores, DEV#1=pending-device |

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

Divider timing is pending a physical device.

## Full gate

[Full gate at c9b6f2c4](https://github.com/abhishekpushp07-debug/eyes/blob/10de158ff40ee0f9962f1c7362825547bcd4a2b2/docs/checks/gate.md) passed on 25 December at 16:46 IST in 16 min 56 s. All 2,394 tests passed with 0 skipped. All reference images matched. Coverage, ledger and timing checks passed. Edition 15 accepts this run for Phases 20–22. The mount scan found 0 unmounted files in Phases 20–22. The Compose inventory found 0 unstable parameters across 83 declarations in the four D areas. The divider still needs timing and memory measurements on two phones.

# Phase 21 report

The phase gate passed. 24 of 25 pockets are done. P21.24 needs phone measurements.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P21.01 | JVM#1=4 index cases, items=5000, bytes=2859672 and 2848234 |
| P21.02 | JVM#1=5 query cases, ranked hits=5, conversations=3 |
| P21.03 | JVM#1=31 samples, three terms=0.15801 ms, one letter=3.68645 ms, insertion=0.02557 ms, JVM#2=0 premature or alternate hits in 300 mini runs and 300 Episode 1 runs |
| P21.04 | SHOT#1=5 named search states, JVM#1=4 keystrokes, 80 ms debounce |
| P21.05 | SHOT#1=3 time views, JVM#1=1 text lookup over 3 handle moves, window counts=2,3,2,3 |
| P21.06 | JVM#1=7 session cases, confirmed messages=1, read-only actions=0 |
| P21.07 | 11 suites, 37 joined checks, 0 skipped |
| P21.08 | 2 typed searches, 2 local option checks, 2 deliberate failures |
| P21.09 | SHOT#1=6 list images, JVM#1=2 visibility tests, independent failures caught=3 |
| P21.10 | JVM#1=20, mini_files=2, failures=0, skipped=0, missing_document_error=1, API_checks=2 |
| P21.11 | SHOT#1=6 reader images, JVM#1=1 exact line 7 submission, mounted search and save=1 |
| P21.12 | SHOT#1=4 register images, adjacent selection checks=2, narrow register checks=1 |
| P21.13 | SHOT#1=3 clock images, JVM#1=12 clock session checks, 3 visibility checks and 2 mounted delivery checks |
| P21.14 | JVM#1=9 clock binding cases, choices=3 |
| P21.15 | JVM#1=2 mounted group comparisons, standalone submissions=1 per case, clock inputs=0 |
| P21.16 | JVM#1=3 axis and 2 gesture cases, tick scales=4, inputs on selection=0 |
| P21.17 | SHOT#1=6 question bar images in 2 themes |
| P21.18 | JVM#1=3 episode tests and 1 compiler check, binding problems=0, tool coverage=3/3, files=3, absent names=2 |
| P21.19 | SHOT#1=4 archive images, displayed messages=8, dated groups=2 |
| P21.20 | JVM#1=20 reveal points, future hits=0, alternate hits=0 |
| P21.21 | 49 references, 8 joined clock and search updates, stale time strip differed by 4578 pixels |
| P21.22 | JVM#1=3 matched routes, unrelated inputs accepted=0, hint delay=2 seconds |
| P21.23 | JVM#1=2 Android semantics cases and 12 mounted controls |
| P21.24 | Phone measurements pending. BUILD#1=1 search benchmark compiled, setup faults detected=5, DEV#1=pending-device |
| P21.25 | BUILD#1=1 green gate at c9b6f2c4, 2394 passed, 0 failed, 0 skipped, DOC#1=3 tool routes, 49 images and 0 privacy leaks |

## Search on the phone

Jo pehle dekh chuke hain, use shabd ya waqt se dhoondh kar jawab de sakte hain. Jo abhi tak nahi dekha hai, woh talaash mein kabhi nahi dikhega.

## Measurements

P21.05 issued one text lookup while the player moved the end handle once and the start handle twice. With the previous behavior the same sequence ran four lookups. The time strip counted 2, 3, 2 and 3 messages, including a message without the search term. The results kept the newest equal-ranked hit first. Clearing the text showed all three messages in time order.

The synthetic index held 5,000 messages averaging 14 words. The retained heap sample measured 2,859,672 bytes against a 3,000,000 byte limit. The joined search test used 15 warmups and 31 measurements per operation.

| Operation | Median | Budget |
| --- | ---: | ---: |
| Three terms | 0.15801 ms | 10 ms |
| One-letter prefix | 3.68645 ms | 15 ms |
| Append one message | 0.02557 ms | 0.2 ms |

Earlier prefix samples under load reached 30.37334 and 19.56960 ms. The isolated measurement above uses the original test and limits.

The privacy checks found zero premature hits and zero alternate-branch hits. They used 300 seeded runs across the two mini episodes and 300 runs of the first reference episode, with two reveal points per episode. The screen check also covered 20 distinct reveal points with ungranted pin titles.

## Episode 1 and reference images

The three routes use the file list and group clock. Finding the intended line sets the reason flag. Choosing the voice note keeps the second chance. Trying an unrelated message leaves the input count and world hash unchanged.

The 49 phone references cover search and time filters (13), the clock (10), the question bar (6), file listings (6), documents (6), archive views (4) and logs (4). Physical typing and frame measurements remain pending.

## Writer handoff

The current writing brief lists 59 requests. There are no outstanding file contents listed for Episodes 2, 3, 4, 5 or 6. The compiler adds document requests when episode pins reference those files.

## Full gate

[Full gate at c9b6f2c4](https://github.com/abhishekpushp07-debug/eyes/blob/10de158ff40ee0f9962f1c7362825547bcd4a2b2/docs/checks/gate.md) passed on 25 December at 16:46 IST in 16 min 56 s. All 2,394 tests passed with 0 skipped. All reference images matched. Coverage, ledger and timing checks passed. Edition 15 accepts this run for Phases 20–22. The mount scan found 0 unmounted files in Phases 20–22. The Compose inventory found 0 unstable parameters across 83 declarations in the four D areas. The separate P21.24 typing benchmark needs two phones.

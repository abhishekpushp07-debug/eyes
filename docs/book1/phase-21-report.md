# Phase 21 progress

Reviewed 5 of 25 pockets. The other 20 await prerequisite marks and remaining review. The phase gate is still open.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P21.09 | SHOT#1=6 list images, JVM#1=2 visibility tests, independent failures caught=3 |
| P21.10 | JVM#1=20, mini_files=2, failures=0, skipped=0, missing_document_error=1, API_checks=2 |
| P21.11 | SHOT#1=6 reader images, JVM#1=1 exact line 7 submission, mounted search and save=1 |
| P21.12 | SHOT#1=4 register images, adjacent selection checks=2, narrow register checks=1 |
| P21.19 | SHOT#1=4 archive images, displayed messages=8, dated groups=2 |

## Search on the phone

Jo pehle dekh chuke hain, use shabd ya waqt se dhoondh kar jawab de sakte hain. Aage ki baat aur doosre raaste ke sandesh talaash mein nahi dikhenge.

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

## Remaining work

| Pocket | Work | Awaiting |
| --- | --- | --- |
| P21.01 | The search index | P20.25 |
| P21.02 | Queries and ranking | P21.01 |
| P21.03 | Fast, and blind to the future | P21.02 |
| P21.04 | The search surface | P21.02 |
| P21.05 | Search by time | P21.04 |
| P21.06 | Using what was found as the answer | P21.04, P18.10 |
| P21.07 | A tool question in progress | P21.06 |
| P21.08 | Falling back to the option list | P21.07, P20.01 |
| P21.13 | The clock surface | P21.07 |
| P21.14 | Binding a clock question | P21.13 |
| P21.15 | The info page as an artifact | P21.13 |
| P21.16 | The time axis | P21.13 |
| P21.17 | A question travels with the player | P21.07 |
| P21.18 | Episode 1's tools, bound and played | P21.08, P21.14 |
| P21.20 | What search must never do | P21.03, P21.04 |
| P21.21 | Goldens for the instruments | P21.04, P21.05, P21.13 |
| P21.22 | Episode 1 solved with real tools | P21.18, P20.20 |
| P21.23 | Instruments for screen readers | P21.13, P21.04 |
| P21.24 | Typing into search on a device | P21.04 |
| P21.25 | Phase 21 gate | P21.20, P21.21, P21.22 |

The named source and test files are present. A waiting row can include individual results. It still needs its prerequisites and final review. Older notes in `docs/blockers` describe the pre-integration snapshot. Use the ledger for current status.

# Book 1 ledger audit · in progress

At the [restart snapshot](../hand/E-audit.csv) on `de1d644d`, the ledger contains 625 distinct IDs.
It lists 538 done, 27 pending-device, 60 waiting and zero blocked. The 60
waiting records belong to Phases 23–25. The results below measure record quality
separately from those statuses.

| Check kind | Required |
| --- | ---: |
| BUILD | 113 |
| DEV | 33 |
| DOC | 72 |
| JVM | 490 |
| SHOT | 112 |
| SIM | 11 |

The full-history audit exited 1 with 581 findings across 368 IDs.
One pocket can have several. No dependency conflicts or missing device-list
entries were reported.

| Phases | Waiting | Commit links | Evidence | Unresolved notes | Total |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1–7 | 0 | 16 | 114 | 1 | 131 |
| 8–13 | 0 | 84 | 53 | 0 | 137 |
| 14–19 | 0 | 144 | 79 | 6 | 229 |
| 20–22 | 0 | 0 | 0 | 0 | 0 |
| 23–24 | 37 | 0 | 0 | 0 | 37 |
| 25 | 23 | 0 | 2 | 22 | 47 |
| All | 60 | 244 | 248 | 29 | 581 |

Of the 244 incorrect commit references, 213 resolve to a subject that does
not start with the pocket ID and 31 have no matching commit in this history.
There is one matching subject for 62 of these IDs. The other 182 have several
candidate commits. Owners should link the change that delivered the work.

The two remaining E evidence gaps are the final release scan (P25.11)
and the fresh-clone exit checks (P25.25). The restart list included 22 historical E notes.
Seven now have resolution references, leaving 15 open. Phase 20–22 references, evidence and notes now
pass all three checks. No earlier owner's marks were changed in this audit.

The previous 20 audit tests passed. Replacing a measured value with `ok` adds a
finding. A new test first reproduced acceptance of a placeholder with three
files present and no measurement. Both the single and labelled versions
now fail. The change exposed 50 such rows, 46 in D and four in E.

For multiple checks use `JVM#1=tests=3; SHOT#1=captures=4` with a separate
ordinal for each kind. Include a reachable pocket commit, a phone name when
measured and a line in `pending-device.md` for a physical check still waiting.
The workflow waits are over. P01.16 at the snapshot still cited the run’s
source revision in place of the pocket commit and lacked both check labels.
After the snapshot, `11c2cdd3` corrected the link and the evidence. The
reviewer verified the reachable commit, rejected both missing-label
variants and restored the row. The table retains the original findings
until a new joined candidate warrants a full audit.

## Reconciliation after the snapshot

B’s [measurements and source map](../questions/B.md#book-1--proposed-p08p13-historical-corrections-for-e)
at ca68bba0 cover 92 IDs. Of 84 links verified by e_watch, 41 point
directly to the implementation. The other 43 cite both a pocket record
and the bulk import in the notes. The latter brought in 21 Phase 10
changes at a288e6735 and 22 Phase 12 changes at 31eb6b2dc. Of those
43 pocket records, 19 refer to related work and 24 only recorded status.
The bulk commit supplies the source in each pair. A status entry alone
is insufficient to establish a code change or a passing test.

e_scene reviewed the 51 supported measurements. Both P13.21 build checks
remain open. A trial against synthetic archives cannot establish the
requested signed run and fixture rejection. P13.10’s old 98.635823 ms
median does not measure startup on the new compiled data.

C proposed 144 references and historical measurements at c7b2a549.
The lead and e_check verified every reference against de1d644d ancestry
and exact pocket subjects. Of 144 accepted links, 131 kept C’s choice and
13 moved to later coverage or reports. P15.21 cites 7987fbfc for its
render diagnostics and 36818dc6 for the actual 68 reference images.

e_scene and e_watch checked the individual measurement sources. They
supported 72 historical labels. The separate P16.23 literal probe with
the project rule added one new measured BUILD result. Six existing
resolution notes now link to the commits that recorded the fixes.

The first reconciliation addressed 223 of C’s 229 findings. D and Watch26
then supplied two independent component matrices at 6e204398. P17.05
covered 48 bubble cases, P17.06 covered 16 emoji cases. e_watch verified
the scope. C supplied 14 more component frames at 1324246c.
Six headers, four group views and four timed arrivals cover P16.08,
P16.11 and P17.15. The negative controls failed and the original frames
were restored. e_watch verified these three labels against the reviewer
measurements. The selected release font report for P17.06 remains open.

D’s [proposal](../hand/D-audit.csv) at a5e74a11 covers 131 findings.
P01.16 accounts for three already corrected. e_check and e_scene confirmed
15 additional reachable references and the lead applied 109 labelled
measurements after review. All earlier results and acceptance marks remain.
The original two P03.25 build exits are absent. A later successful gate
and a count of ledger rows cannot establish either exit. P06.09 lacks
an independently confirmable public count. P07.12 retains its open
self-jump specification conflict. These four findings stay open.

The original obstacle notes for P25.02, P25.03 and P25.22 now cite
be1b140e, 8b040210 and ccafe286. All three remain waiting in the ledger.
Two more original availability gaps have been distinguished from acceptance.
P25.05 at 04c61399 has a mounted 40-point restoration runner, but its scroll
assertion failed. P25.12 at 8f49831a has all three measured journeys and
both token palettes. All scales failed. The [measurements](phase-25-report.md)
and the ledger keep both failures visible. The P25.14 hub check at a19eac55 and the mounted
solo archive check at 9a35e652 supply a sixth historical reference.
The P25.01 task registration and ordering at ea0c8687 and a6a022c1
supply a seventh reference. The reader reported 77 facts in its first
measurement and correctly failed with missing evidence. This establishes
availability only. Of 22 historical notes, 15 remain open. The 47 waiting marks are unchanged.

The [requests](../questions/E.md) list outstanding evidence. These are
row-level checks, separate from a full audit of the selected candidate.

### Outstanding items from the restart list

### Selected run at 40dd5131

E ran the audit once on this clean, non-shallow checkout with 3,282
reachable commits. Exit 1. All 625 IDs occurred exactly once. The six
check totals above were unchanged. All 625 commit references matched.
The two stated departures are listed below.

The [open list](../hand/E-open.csv) contains all 71 findings across 53
IDs. They match the remaining entries in the restart list individually.
There are 47 waits, 16 unresolved notes and eight missing measurements
(seven BUILD and one DOC). The 16 include P07.12 and 15 in Phase 25.
The check labels are still open even where earlier ledger marks say done.

The ledger marks 551 done, 27 pending-device, 47 waiting and none blocked.
Five of the 551 have an unresolved finding, as does P25.19 in the device
queue. The audit cannot certify the other marks as passed on this revision.

| Scope | Outstanding | Breakdown |
| --- | ---: | --- |
| D | 4 | 2 original build exits, 1 document check and 1 specification decision |
| B | 2 | Both P13.21 release checks |
| C | 1 | Selected release font report |
| E | 64 | 47 acceptance marks, 15 unresolved notes and 2 build results |

### Integration work by direct requirement

The scope column classifies the 47 waiting IDs by their own checks.
The waiting_for column lists only direct dependencies marked waiting.
An empty field does not establish acceptance.

| Scope | IDs | Basis |
| --- | ---: | --- |
| Integration | 38 | 22 in Phase 24 and 16 in Phase 25 with no direct DEV check or required playtest feedback |
| Mixed | 8 | P23.25, P24.25 and P25.06, .08, .12, .18, .20, .25 also require a physical check or owner decision |
| Playtest-dependent | 1 | P25.21 requires actual feedback before pacing changes |

Of the 38, five need release evidence (P24.21 and P25.04, .09, .10,
.11). The other 33 include dependency waits, the viewer format deviation
and the first-right answer shortfall. This count does not grant approval
for an export. The P24.19 host test covers accounting. Its separate 80 MB
device budget is still unmeasured. Earlier checks and device obligations
stay visible even where they sit outside these 47 rows.

The 35 entries in the device inventory consist of 27 device-queue marks
and eight mixed waits. They cover 33 DEV checks and the two additional
physical obligations P01.06 and P13.01. No phone or owner result was
inferred. The exit audit, release proofs and actual owner decision remain
open.

## Differences from the work orders

The reader found two explicit reasons at this revision.

| Pocket | Measured difference and reason |
| --- | --- |
| [P24.10](phase-24-report.md) | The Android loader has no ASTC override. Preflight budgets for the actual provider choices of ETC2, BC3 or RGBA8. Hardware confirmation is open. |
| [P25.03](phase-25-report.md) | 90 authored questions include eight conditional alternatives outside the first-right path. On 3aac34a1 first-right settled 82 in 82 submissions and the seeded journey settled 81 in 108 submissions. The union was 85. The 90-answer requirement remains open. |

Older rows still describe changes in free text. Reconcile these with their
owners before acceptance. The screen preview, isolated media and paired
title comparison are limited evidence. The full journey, final release
and physical checks remain open.

## Inventory and history check at 756122a4

The pending inventory at 2c2f590c contained exactly 35 active entries,
one for each of 27 queued and eight mixed obligations. Neither P01.16
nor P11.21 remained in the queue. The standalone reader previously
accepted three invalid tables. It now counts active occurrences and
rejects stale, duplicate and out-of-book IDs. A control that collapsed
duplicates failed one of five cases. Restoring the reader passed all
five. The complete unit suite passed 25/25 in 4.012 s. Completed history
and prose stay outside the active inventory.

The first full check with this reader at 756122a4 covered 3,358 reachable
commits. Exit 1 with 72 findings on 54 IDs. The additional finding was
a second subject starting with P07.17 after 360c0ed3. The original
row and its 200-journal result appear verbatim in
1e5250d83e4b0527048a0340c1043274ebf51649. That full ID replaces the
ambiguous subject lookup. It does not change the historical measurement
or establish throughput on the joined build. The same audit printed
only one deviation. E restored the P25.03 reason from 40dd5131 alongside
the later notice findings. The first-right requirement remains 90.

### Result after the two evidence corrections

At 6b70c236c52cf40df4d1da6f554c4699710ac178 the audit read 3,359
reachable commits in a clean checkout. Exit 1. The diagnostics matched
the earlier 71 lines on 53 IDs in [the open list](../hand/E-open.csv).
Both deviations printed, including the updated third-episode context.
No device work was resumed. The full exit check remains open.

### Joined 172 · af3b90af8403f4d5cb013752a6380837e934d08a

A clean working tree with all 3,399 reachable commits returned exit 1.
All 71 findings on 53 IDs match [the open list](../hand/E-open.csv).
The 47 acceptance waits split into 38 integration-only, eight mixed
and one requiring playtest feedback. All 67 listed edges to waiting
parents match the pocket index. The list omits dependencies whose
status is pending-device. The two deviations were printed.

| Finding | Count |
| --- | ---: |
| Waiting for acceptance | 47 |
| Unresolved or unacknowledged notes | 16 |
| Missing build evidence | 7 |
| Missing documentation evidence | 1 |

The 625 unique IDs still include 551 historical done marks, 47 waits
and 27 pending-device. Five historically done pockets have seven open
findings. The 16 open notes do not indicate 16 ledger rows marked
blocked. There are zero such rows. The pending inventory has 35 entries
including the eight mixed waits. No phone or owner result was inferred.

### Joined 183 · ac865d96409f1ccf9446a8e5a6e78b88fccc150d

The clean checkout had 3,434 reachable commits. The audit returned 1.
The 71 diagnostics on 53 IDs are byte-identical to joined 172.
[The open list](../hand/E-open.csv) accounts for all 47 waits, 16
unresolved notes, seven missing build records and one missing document.
Fourteen notes belong to waits, one to a historical done mark and one
to a pending-device row. None is a ledger status of blocked.

Of 625 distinct IDs, 551 carry done marks. Seven findings remain on
P03.25, P06.09, P07.12, P13.21 and P17.06 among those 551. There are
38 integration-only waits, eight mixed and one awaiting playtest
feedback. The 27 pending-device rows and eight mixed waits account
for the 35 physical entries. Of the 67 links to waiting parents, 66
start at waits. The other runs from P25.19 to P25.18.

The earlier 3,430-commit check printed only the P24.10 deviation.
Joined 182 restored the missing P25.03 label. Both reasons printed
at joined 183. The 82/90 first-right count remains below 90.
No acceptance changed.

### Joined 199 · 4bbd51aa6f0bec8b6b7b99f1dcbf002399641d83

The isolated checkout was clean with 3,493 reachable commits. The audit
exited 1. The result and every issue line match joined 183 exactly.
All 625 ID and status pairs remain unchanged. Both P24.10 and P25.03
deviations were present.

| Check type | BUILD | DEV | DOC | JVM | SHOT | SIM |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Indexed | 113 | 33 | 72 | 490 | 112 | 11 |

The [open list](../hand/E-open.csv) still covers 71 findings on 53 IDs.
There are 47 waits, 16 open notes, seven missing build results and
one missing documentation result. Five of the 551 historical done
marks carry seven findings. There are 38 integration waits, eight
mixed waits and one waiting for playtest feedback. The 27 device rows
and eight mixed waits account for the 35 physical entries. No verdict
changed because a narrower control passed.

### Joined 211 · c6a4cd05bdbb2484a5a2a1cc249e206ee36bde24

The clean, non-shallow checkout had 3,542 reachable commits. The
audit returned 1. Its totals, two deviations and all 71 findings
matched joined 199 byte for byte. The [open inventory](../hand/E-open.csv)
retains 53 IDs. Of the 625 rows, 551 are marked done, 27 pending-device,
47 waiting and zero blocked. Five done marks still carry seven findings.
Of the 47 waits, 38 are integration only, eight also need a device and
one needs playtest feedback. No acceptance changed.

### Joined audit · 27 December 2026 · eebd71a9

The [selected-history check](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52138801437)
read 3,694 reachable commits and 625 rows. All 69 outstanding findings on 51 IDs
matched [E-open.csv](../hand/E-open.csv), including multiplicities. Replacing
P06.09's checks with `ok` added exactly the JVM and DOC failures. The comparison
passed. The ledger itself still fails with 47 waits, 15 unresolved notes and
seven missing build results. Three historical done rows account for five of
those results, two at P03.25, two at P13.21 and one at P17.06.

The totals remain 113 BUILD, 33 DEV, 72 DOC, 490 JVM, 112 SHOT and 11 SIM.
Recorded deviations are P07.12 (equality), P24.10 (texture limit) and P25.03
(conditional coverage). No acceptance changed. The ledger has 551 done marks,
27 pending-device, 47 waiting and zero blocked. Counting only waiting parents
gives 67 links. P23.25 directly gates P24.01 and reaches 45 waiting descendants.
P25.24 remains independently actionable.

- P06.09 · 10496cd8. The five entries in the Episode 1 binding header on
  lines 2–6 contain 1, 1, 2, 1 and 4 line references, all nine distinct.
  Removing each prefix separately failed five controls. The JVM result is unchanged.
- P07.12 · b1ff7f93 implements the rule and 4f7c6ea2 records ADR-0009.
  D's 66e644f0 supplies the disposition. In the isolated dispatch check
  with substitute world types, equality misclassification caused 18 mismatches
  and early cursor movement caused 81. Restored dispatch matched 144/144.
- P09.20 · The [previous comparison](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52138601810)
  identified one additional ambiguous subject. Pinning 51735700 restored
  the exact director implementation with four tests and 50 recorded restores.

The original P03.25 checkout at a689b476 contains only the three phase
reports in `docs/book1`. Its LedgerCheckTask requires `docs/book1/pockets.json`.
The first joined restoration of that file is e28b472e. The later index
cannot establish either historical build exit on the original 75 rows.

### P13.21 · Signed QA controls at c63574e9

[Run 52141002612](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52141002612)
used the isolated review identity, demo-two and a disposable certificate.
Both release content tasks passed on the clean archives. Adding a copy
of the first episode under the unrequested mini path changed no previous
title payload or metadata. Exactly the two inspection tasks failed for an
unrequested fixture. Both passed after removal. All six signatures matched
the temporary certificate. The key and archives were not published.

| Trial | APK bytes | Bundle bytes | Font entries in either |
| --- | ---: | ---: | ---: |
| Clean | 15,454,474 | 15,666,158 | 0 |
| Injected | 15,456,578 | 15,668,333 | 0 |
| Restored | 15,454,474 | 15,666,158 | 0 |

This accounts for the two missing P13.21 checks. The revised open list
contains 67 findings on 50 IDs. P17.06 still needs the selected release
size report. The QA run neither ran the campaign nor approved the export.

## P25.24 · Joined audit at b1090ed0

[Full-history comparison](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52149804135/job/161257834864) · 27 December 2026. The reader walked 3,731 commits and 625 rows. It matched all 67 findings on the 50 IDs in [E-open.csv](../hand/E-open.csv). The negative control changed P06.09 to `ok` and added both expected failures, JVM#1 and DOC#1. That verifies the comparison and control. The audit still has open findings.

| Finding | Count | Detail |
| --- | ---: | --- |
| Awaiting acceptance | 47 | One in Phase 23, 23 each in Phases 24 and 25 |
| Unresolved or unacknowledged notes | 15 | Includes P25.19, which awaits device evidence |
| Missing BUILD checks | 5 | P03.25 × 2, P17.06, P25.11 and P25.25 |

Totals remain 490 JVM, 33 DEV, 113 BUILD, 112 SHOT, 11 SIM and 72 DOC. P07.12 and P24.10 retain the reasons above. For P25.03, [the five histories](phase-25-report.md#p2503--five-carried-histories-at-d4e4af33) now cover all 90 definitions together. The original first-right result is still 82/90. Contract disposition and candidate checks remain open.

The inventory counts evidence recorded in the ledger. Current regressions such as [P19.24](phase-19-report.md#p1924--development-placeholder-comparison) are tracked separately. A historical mark does not clear a failing comparison.

## P25.24 · Candidate identity and final rows at 22f597ca

[28 December 2026 comparison](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52181305769/job/161359205294)
read 3,802 reachable commits and 625 rows. The clean checkout before and after the audit matched
the published tree `f81da6ea7b0ec8e4c47683a709bf6757d1e585e7`. Replacing P06.09 with
`ok` retained every original finding and added exactly the two missing JVM and DOC results.
The comparison passed with **clean_audit=0**. The audit remains open. The six check totals
and the three deviations above are unchanged.

| Rows | Findings | Outstanding |
| --- | ---: | --- |
| P25.24 | 2 | Acceptance and unresolved blocker. Parents are P25.19 pending-device and P01.18 done. |
| P25.25 | 3 | Acceptance, BUILD#1 and unresolved blocker. P25.24 is one of eight parents. |
| 48 other IDs | 62 | 45 acceptances, 13 notes and 4 BUILD results |
| Total | 67 | 50 distinct IDs |

## P25.24 · Reconciliation at 9a423164

The [28 December comparison](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52188029974/job/161380913192)
checked 3,814 reachable commits and the same 625 rows at tree
`5452224fc80852fccc130e4c538fbf165e83c8cf`. It compared each open ID and its parent
statuses against the pocket index and ledger. The [open rows](../hand/E-open.csv)
carry 106 direct parent links, with 67 waiting, six pending-device and 33 done.
P25.07 remains a pending-device parent of P25.25. These counts describe links.
The finding counts above remain unchanged. The P06.09 mutation added only the
expected JVM and DOC failures. The run reported **clean_audit=0**.

The [CTO decision](https://github.com/abhishekpushp07-debug/eyes/blob/0a624af68bb3d85147d3bf677132e6d5493d141a/docs/cto/next.md)
authorizes one conditional publication. Both rows remain waiting. After all other
findings and prerequisites have genuine evidence, E may prepare P25.24 and P25.25
together in dependency order in an unpublished proposal. Neither row may predict
its own verification result. A reviews the independent run record for the exact
commit and tree, including the four clean exits, six totals, deviations and mutation.
Use fresh full-history clones for gate, sliceCheck, seamCheck and the full audit,
with a separate pristine checkout for tree checks. Require 625 supported done rows
and zero findings. Only E may fast-forward that unchanged candidate from the same
live parent. Recheck the published revision from a fresh clone. Owner GO remains
required for closure or a tag.

## P25.24 · Open findings at 6be77c6f

A cross-check of [E-open.csv](../hand/E-open.csv) against the ledger, phase requirements
and listed blocker notes accounts for **62 findings on 48 IDs** before the final pair.
Each ID appears once below. The columns count separate findings on the same row.

| Pockets | IDs | Acceptance | Open note | Missing BUILD |
| --- | ---: | ---: | ---: | ---: |
| P23.25, P24.01–P24.22, P24.25 | 24 | 24 | 0 | 0 |
| P25.01–P25.03, P25.05, P25.12, P25.14, P25.16, P25.22, P25.23 | 9 | 9 | 0 | 0 |
| P25.04, P25.06, P25.08–P25.10, P25.13, P25.15, P25.17, P25.18, P25.20, P25.21 | 11 | 11 | 11 | 0 |
| P25.11 | 1 | 1 | 1 | 1 |
| P25.19 (pending-device) | 1 | 0 | 1 | 0 |
| P03.25 (done) | 1 | 0 | 0 | 2 |
| P17.06 (done) | 1 | 0 | 0 | 1 |
| **Subtotal** | **48** | **45** | **13** | **4** |

P03.25 still lacks the original gate and 75-row ledgerCheck exits at a689b476.
P17.06 needs the selected release size report showing zero font files. P25.11 needs
the real release bundle scan. The comparison supplies none of these BUILD results.

| Final row | Findings | Direct parents by ledger status |
| --- | --- | --- |
| P25.24 | 2 · acceptance and open note | P25.19 pending-device, P01.18 done |
| P25.25 | 3 · acceptance, BUILD#1 and open note | P25.04, P25.05, P25.11, P25.14, P25.22, P25.23 and P25.24 waiting, P25.07 pending-device |

Both final rows remain waiting. All **67 findings on 50 IDs** remain open under the
[conditional publication decision](https://github.com/abhishekpushp07-debug/eyes/blob/a6755259/docs/cto/next.md).

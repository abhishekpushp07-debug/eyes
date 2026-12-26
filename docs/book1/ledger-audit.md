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
and the fresh-clone exit checks (P25.25). The 22 historical E notes still
need resolution evidence. Phase 20–22 references, evidence and notes now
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

C proposed 144 references and historical measurements at c7b2a549.
The lead and e_check verified every reference against de1d644d ancestry
and exact pocket subjects. Of 144 accepted links, 131 kept C’s choice and
13 moved to later coverage or reports. P15.21 cites 7987fbfc for its
render diagnostics and 36818dc6 for the actual 68 reference images.

e_scene and e_watch checked the individual measurement sources. They
supported 72 historical labels. The separate P16.23 literal probe with
the project rule added one new measured BUILD result. Six existing
resolution notes now link to the commits that recorded the fixes.

These changes address 223 of C’s 229 findings without changing a pocket
status. P16.08, P16.11, P17.05, P17.06 and P17.15 lack full screen
evidence. P17.06 also needs the final font inventory. The [requests](../questions/E.md)
identify the missing states. This reconciliation does not replace the
next full-history audit or grant release acceptance.

## Differences from the work orders

The reader found two explicit reasons at this revision.

| Pocket | Measured difference and reason |
| --- | --- |
| [P24.10](phase-24-report.md) | The Android loader has no ASTC override. Preflight budgets for the actual provider choices of ETC2, BC3 or RGBA8. Hardware confirmation is open. |
| [P25.03](phase-25-report.md) | 90 authored questions include eight conditional alternatives outside the first-right path. The earlier mounted run confirmed 82 distinct answers and 82 submissions. The seeded journey settled 81 in 108 submissions. Repeat on the selected candidate. |

Older rows still describe changes in free text. Reconcile these with their
owners before acceptance. The screen preview, isolated media and paired
title comparison are limited evidence. The full journey, final release
and physical checks remain open.

# Book 1 ledger audit · in progress

On D `30624c96` with E through `e71580d6`, the ledger has 625 unique IDs.
The rows say 365 done, 16 pending-device, 244 waiting and zero blocked.
The audit does not yet accept all those claims.

| Check kind | Required |
| --- | ---: |
| BUILD | 113 |
| DEV | 33 |
| DOC | 72 |
| JVM | 490 |
| SHOT | 112 |
| SIM | 11 |

The audit exited 1 with 985 findings. Multiple findings can refer to one
pocket. Evidence counts include individual checks without a result and
placeholders that count only files or dependencies. Notes are historical
blocker files without a resolution or owner acknowledgement.

| Phases | Waiting | Commit links | Evidence | Notes | Dependency conflicts | Total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1–7 | 0 | 15 | 112 | 1 | 0 | 128 |
| 8–13 | 0 | 83 | 53 | 0 | 0 | 136 |
| 14–19 | 119 | 102 | 79 | 124 | 0 | 424 |
| 20–22 | 64 | 0 | 82 | 64 | 2 | 212 |
| 23–24 | 38 | 0 | 0 | 0 | 0 | 38 |
| 25 | 23 | 0 | 2 | 22 | 0 | 47 |
| All | 244 | 200 | 328 | 211 | 2 | 985 |

Since `f8f86fc5`, eight E evidence gaps and three original integration
issues have closed. No pocket status changed. The remaining two unverified
E results are the final release scan (P25.11) and the fresh-clone exit
checks (P25.25). The 22 historical E notes still need resolution evidence.
Acceptance also requires the earlier owners to reconcile their rows.

All 20 audit tests passed. Replacing a measured value with `ok` adds a
finding. A new test first reproduced acceptance of a placeholder with three
files present and no measurement. Both the single and labelled versions
now fail. The change exposed 50 such rows, 46 in D and four in E.

For multiple checks use `JVM#1=tests=3; SHOT#1=captures=4` with a separate
ordinal for each kind. Include a reachable pocket commit, a phone name when
measured and a line in `pending-device.md` for a physical check still waiting.
The two owner-authorized workflow waits still require local evidence.

## Differences from the work orders

The reader found two explicit reasons at this revision.

| Pocket | Measured difference and reason |
| --- | --- |
| [P24.10](phase-24-report.md) | The Android loader has no ASTC override. Preflight budgets for the actual provider choices of ETC2, BC3 or RGBA8. Hardware confirmation is open. |
| [P25.03](phase-25-report.md) | 90 authored questions include eight conditional alternatives outside the first-right path. The model settled the exact 82 reachable IDs. The interface run is pending. |

Older rows still describe changes in free text. Reconcile these with their
owners before acceptance. The screen preview, isolated media and paired
title comparison are limited evidence. The full journey, final release
and physical checks remain open.

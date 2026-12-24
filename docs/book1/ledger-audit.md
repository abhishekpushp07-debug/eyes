# Book 1 ledger audit · in progress

On the join with D at `80adb489`, the E review updated 56 rows. The catalogue
and ledger contain 625 unique IDs. Of these, 367 are done, 16 pending-device
and 242 awaiting acceptance. These are ledger states, not a green gate.

| Check kind | Required |
| --- | ---: |
| BUILD | 113 |
| DEV | 33 |
| DOC | 72 |
| JVM | 490 |
| SHOT | 112 |
| SIM | 11 |

At this checkpoint `python3 tools/ledger_audit.py` exited 1 with 905 diagnostics.
A row can have several. The 38 outstanding entries across P23 and P24 were
all waiting. Across P01–P22 there were 181 waits, 155 commit-reference findings,
278 missing individual results and 189 unresolved notes. P25 had 23 waits,
16 missing individual results and 25 inherited draft notes still to reconcile.
The next run must include the remaining changes.

The audit tests passed 19/19. Replacing the measured field of P23.09 in memory
with `ok` added exactly one error, and restoring it recovered the original set.
Removing the owner-note requirement in isolation also caused a test failure.

For multiple checks use `JVM#1=tests=3; SHOT#1=captures=4` with a separate
ordinal for each kind. Include a reachable pocket commit, a phone name when
measured and a line in `pending-device.md` for a physical check still waiting.
The two owner-authorized workflow waits still require local evidence.

## Differences from the work orders

The reader found zero explicit deviation labels at this checkpoint. Several
older rows describe changes in free text. Reconcile these with the phase
reports before acceptance. The E review separates the screen preview from
the complete journey so preview images cannot stand in for a missing ending.
The internal review uses isolated media inputs and preserves the strict
compiler contract. No production voice performance is claimed.

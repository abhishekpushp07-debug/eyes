# Book 1 ledger audit · Incomplete

## Measured at the imported revision

Running `python3 tools/ledger_audit.py` against the ledger and history of
`4f7c6ea28a4c3b00af54d232fdcc408c6bb37daf` before the D commits returned
exit status 1. That revision contains 175 of the 625 required rows. The
index defines these obligations for the rows present. They count required
checks, including outstanding checks.

| Kind | Obligations |
| --- | ---: |
| BUILD | 57 |
| DOC | 26 |
| JVM | 148 |
| SHOT | 1 |
| SIM | 4 |

The 569 findings comprise 450 absent rows, 114 checks whose individual
evidence could not be assigned from aggregate results, one missing device
entry and four open blocker files. A missing association calls for review
of the recorded results. It does not establish a test failure.

## Deviation review

No explicit deviation marker was found in those 175 notes. The self-jump
classification in [P07.12](../blockers/P07.12.md) still requires review.
This audit recognizes notes marked `Deviation:`, `Alternative:` or
`Different approach:`. Review the unmarked notes before final sign-off.

Each multi-check row can link its measurements using `KIND#n=value` in
order within each kind, separated by vertical bars. Keep a device name
separate from the measurement. Include every pending ID in the device
register. A blocker file may record a reachable commit with `Resolved:`
or an explicit owner decision with `Owner acknowledgement:`.

The fifteen isolated unit tests include a synthetic set of 625 unique rows,
a missing measurement and duplicate check labels. The integrated ledger
must be audited again on a fresh checkout with the private index restored.

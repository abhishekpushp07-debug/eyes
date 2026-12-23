# Owner decision pending · Book 1 checkpoint

## Measured

The D base revision is `4f7c6ea28a4c3b00af54d232fdcc408c6bb37daf`. Resolve the checkpoint on this
branch with `git log -1 --format=%H --grep='^P25[.]25:' HEAD`. See the
[exit report](book1/exit-report.md), the [ledger](ledger.csv) and
[open notes](blockers/) for the evidence behind each row. This range has
148 blocked pockets and
55 unsatisfied external prerequisites.

The evidence vocabulary extends the shared model with 31 key constants.
The title pack can carry an optional file directory with typed visibility
rules. The kernel adds a missing file target diagnostic. Older constructor
and copy signatures remain available. Production library pins are unchanged. The [compatibility review](seams.md)
identifies the remaining contracts and missing baselines.

## Pending before the next book

1. Integrate the verified engine, host and compiler interfaces. Recheck
   each blocked pocket against the combined ledger in dependency order.
2. Run the real journeys with the approved assets and compare their results
   with the simulator. Verify accessibility, physical device budgets and
   package contents on the same release revision.
3. Restore the private inputs in a fresh checkout. Record the gate, slice,
   compatibility and full ledger results. Obtain the owner decision before
   tagging or beginning the next book.

This handoff is a checkpoint. No release or completion tag has been issued.

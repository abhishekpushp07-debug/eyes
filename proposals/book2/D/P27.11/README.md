# P27.11 · The recorder app and its list

Isolated JVM proposal adapted from the inherited list. The host installs one instance per
declared recorder using its title metadata and a single lexicon line. Supply a fresh Visit
for each selected title, authorized history, selector state, navigation and restore. The
current callback is a pure read on the same writer. Return null when the original pack,
row, replay, selected take or permission to open history is uncertain.

Pass finished and seeded recordings together, including their approved written lengths,
localized story dates and story start times. The list preserves input order for ties.
Use one distinct thread per recording. A conflicting thread or missing live date withholds
the list. Supply the live date alongside the selector state and update history atomically
on stop. The row accepts monotone interpolated recording time for display. Feed meterPhase
from the separate animation clock. Neither reading changes the selector.

Navigation takes the exact visit and thread. Recheck authorization at the destination
before showing the live or finished view. A tap consumes its page before dispatch.
After uncertain delivery reconcile independently before installing another visit.

Run from the checkpoint root with JDK 21 and existing pinned jars.

```bash
LIB=/absolute/path/to/lib bash proposals/book2/D/P27.11/verify.sh
```

Six synthetic unit cases and one cross-module selector test compile together. Only the
standalone harness needs the internal P27.05 selector. The P27.02 kernel IDs are doubles.
P27.05, P27.10, P13.04 and P13.05 remain prerequisites. Real AppPlugin registration,
host routing, seeds loading, titles, Android and both SHOT variants remain open.
No formal JVM or SHOT pass. Preserve CAST-01, LOG_ROW, level-zero 2D fallback, P25.25,
Book 1 owner GO, approved immutable P26.01 and later chapter holds. No ledger change.

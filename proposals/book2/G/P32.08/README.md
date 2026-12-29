# P32.08 · Carrying a resolved tie

Run `bash check.sh LIB BASE` with Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3 in LIB. BASE is the parent
of the P26.08, P26.11, P32.03, P32.06 and P32.07 proposal directories. Optional third and fourth
arguments override the P32.06 and P32.07 paths. JVM 17, warnings as errors.

- Resolve both anchors uniquely. Supply all matching list sites to ContinuesBinding with the complete
  lowered graph, including branch and retry edges. The earlier choice must precede the later one on
  every path and bind the same sources in the same order.
- After a confirmed resolution, use the earlier option index regardless of input path. Use optionFor
  to look up a tool answer. Verify the stored index is in range before retrieving options[index].
  A null entry means list-only, an empty set means explicit nothing. Both carry no rows. Keep the
  option list available when the earlier resolution is unavailable or keys no longer resolve.
- Open one LinkerCarry with the later columns and the earlier option's stable keys. Derive allowNone
  from the later choice. Draw locked as a fixed thread in column order and use linker for the single
  editable tie. Every touch path must use carry.tap and carry.submit. Never route locked rows to the
  raw linker. For P32.22 pass linker and locked together so the reader disables the same rows.
- Preserve the new answer and revision across confirmation. Depart on snapshot or attempt change.
  Returning false from submit means definite refusal. Reconcile unknown outcomes before retrying.

Synthetic compiler and surface checks only. Real mini, journal and branch facts, P08.01, shared
targets, renderer and host wiring remain open. Adoption requires P25.25, owner GO and approved P26.01.

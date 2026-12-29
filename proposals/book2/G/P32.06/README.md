# P32.06 · Tying rows across lists

Run `bash check.sh LIB BASE` with Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3 in LIB. BASE contains
the P26.08 and P32.03 proposal folders and defaults to the parent directory. JVM 17, warnings as errors.

Create a ListLinker for one live question and visible snapshot. Provide two to four columns in binding
order with unique resolved immutable row keys and exact labels. Use photograph for scanned rows.
LinkerState.Target is a zero-based position. ListLinker resolves it to the row key for the existing
GatherBoard.SetOf or Nothing answer. Keep the normal option list available below the tool.

- Tap to select, replace in the same column or remove a selected endpoint. Untie removes an entire tie.
  Use beginTie to start a second tie when permitted, activate to return to a tie, or tieSelected for
  a complete radio selection. A partial tie needs a second column before submission.
- We interpret P32.07's one-row-per-column rule to mean only the active tie supplies the answer.
  Removing it never promotes a previous tie. An empty active selection requires explicit allowNone.
- Capture answer and revision together on the UI thread. Use submit after confirmation, recheck host
  visibility and return false only for a definite refusal. An unknown outcome stays locked. Call
  depart when leaving or replacing the attempt. A changed preview must cancel its prior confirmation.
- Measure a minimum column width in pixels. Lay out columns using left and width, use one overlay
  for threads between measured row anchors and keep chips fixed above narrow scrolling columns.
  Use the same chips in the answer bar. Matching text has no effect on presentation.

The two drawing cases use synthetic geometry. Real ListLinkerShots, Compose, hit testing, the live
answer path, P22.04 and original checks remain open. P25.25, owner GO and approved P26.01 still gate adoption.

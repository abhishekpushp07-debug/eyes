# P32.12 · Long day page

Run `bash check.sh LIB PAGE_LAYOUT` with the Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2
and Hamcrest 1.3 in LIB. PAGE_LAYOUT is the existing
`apps/ledger/src/main/kotlin/studio/apps/ledger/page/PageLayout.kt` from the reference checkout
at `5318a2bce38e7d2a08aaed51390d89613e977155`. The runner compiles to JVM 17 with warnings as errors.

Use one LongPage per measured LedgerPage and font configuration. Supply its runs and complete bank,
the available width and height below the date, fixed measured row height, dock height and the two
DayPage text measurements in pixels, including the existing touch minimum. Each height must fit
in half the viewport. Use FillState::select on the live instance. Route taps and restored selection
to focus. Next and previous follow run order and stop at the ends. Show remaining(fill.values)
as a plain number. Apply the existing edit and clear actions separately.

Place boxes relative to the start edge at line times row height minus scrollPx. Clip the paper at
bankTopPx, keep the bank below it and route vertical drag deltas there to dragBankBy. Allow independent
horizontal panning on a row wider than the paper. Reuse the existing controls for repeated chips.
Invalidate placement after input. No answer key enters measurement, navigation or counting.

The isolated tests use synthetic advances on a 360 × 640 grid at scales 1.0 and 1.3. Real typography,
Compose input, clipping, overflow panning, semantics, state restoration, the specified episode JVM
check and half-filled docked LongPageShots are open. Verify P22.13, P22.14 and P32.01 before adoption.
P25.25, owner GO and approved P26.01 book2-start still gate integration.

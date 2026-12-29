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

## Read a signed page

Only the optional host links P35.10. Run the wider check with
`bash check.sh LIB PAGE_LAYOUT BASE P35_10 [SIGNED]`. BASE is the same reference root.
P35_10 is `proposals/book2/A/P35.10` at ff2676a8ebaa511d9202148e4576924255b4e3c0.
SIGNED defaults to its signed folder. The runner checks the three A source hashes and
uses the A test fixture, Kotlin coroutines 1.11.0 and the original line index. It narrows
the engine declarations to the query fields, aliases persistent lists to read-only lists,
stubs the session and omits the Compose marker. No engine state is written.

On the UI thread use one CommittedLongPage per focused SignedNotebook. Supply a current
predicate tied to the exact publication, selection authority and absence of pending removal.
For a fresh chip press, resolve the exact page inside select with
`{ fromChip(shown, opening, episode, id) }`. This keeps lookup between authority checks.
The Page overload accepts an already authorized handle from current results. A missing or
foreign page keeps the prior visit unless the predicate or lookup replaced or cleared it.

Read Sheet.size and sheet[index] for that visit. Cell.box and Cell.text are nullable and
check the visit again when a deferred draw or speech callback runs. Skip missing values.
Use the box run to distinguish handwriting from print. Never cache a returned box, run
or text in a callback. Apply the existing viewport scroll and overflow pan. The signed
page has no editable bank.

Call clear before leaving the page or replacing results. Withdraw the book and clear all UI
references before focus loss, removal or publication change, even with no scheduled draw.
Use the same authority check with SignedNotebook.find. No lookup, queue or replay during
removal. After the exact terminal receipt, rebuild from verified originals and require a new
press. Reader retirement never ends the writer's lifetime. Actual session authority,
Compose, TalkBack and the P35.10 cross-team review remain open.

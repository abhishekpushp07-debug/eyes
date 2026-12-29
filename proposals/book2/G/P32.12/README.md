# P32.12 · Long day page

Run `bash check.sh LIB PAGE_LAYOUT` with the Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2
and Hamcrest 1.3 in LIB. PAGE_LAYOUT is the existing
`apps/ledger/src/main/kotlin/studio/apps/ledger/page/PageLayout.kt` from the reference checkout
at `5318a2bce38e7d2a08aaed51390d89613e977155`. The runner compiles to JVM 17 with warnings as errors.

Use one LongPage per focused edit visit, measured LedgerPage and font configuration. Supply its runs and complete bank,
the available width and height below the date, fixed measured row height, dock height and the two
DayPage text measurements in pixels, including the existing touch minimum. Each height must fit
in half the viewport. Bind current to a cheap UI-thread check of this exact page, live edit grant
and absence of pending removal. Bind select to FillState::select on the same visit. Keep the
original LongPage in gesture callbacks. Route the position returned by blankAt(startPx, yPx)
and restored selection to focus. Next and previous follow run order and stop at the ends.
Show remaining(fill.values) as a plain number when present. Hide it on null. The host must
check the same grant for its separate bank edits and clear actions.

Call withdraw and drop references before focus loss, permission changes, removal or replacement,
even between input events. Cancel ongoing gestures and hide the paper and bank. Withdrawal or
one failed check permanently retires this view. Its retained callbacks cannot select, place or
obtain new boxes. Do not cache returned boxes or text. A false navigation result also covers
withdrawal during selection. Never replay the action. After a new grant rebuild the page and
require a fresh press. Actual grant wiring remains open.

Call place with a reusable Placer on each frame. Its index addresses boxes, excluding line breaks.
Keep the full measured size at (start, top) and clip each child and touch target to the supplied
half-open rectangle. All coordinates are relative to the paper's top and start edges. Keep the
bank below bankTopPx and route vertical drags there to dragBankBy. On paper use scrollBy and
panBy(yPx, deltaPx). Each overflow row pans separately. Focusing a blank reveals its start.
Input during placement ends the pass. Schedule a fresh frame after input. Reuse the existing
controls for repeated chips. No answer key enters measurement, navigation or counting.

The isolated tests use synthetic advances on a 360 × 640 grid at scales 1.0 and 1.3, plus a narrow
viewport for clipping, hit testing and overflow. Real typography, Compose gestures and pixel clipping,
semantics, state restoration, the specified episode JVM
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
Bind previousChip(opening, number) during the opening visit. Omit number only for a unique
page. On a fresh tap call chip.press with current dimensions and measures. The press
checks the original handle and address again. Selection or clear retires all older chips.
Use select(Page, …) for an authorized result from the current search.

Keep only the sheet and index in deferred callbacks. At dispatch call sheet.draw(scrollPx,
painter) or sheet.speak(index, announce). Each delivery checks the visit. Paint at the
supplied top and box offset, clipping partial rows and applying horizontal pan. The signed
page has no editable bank. Do not cache boxes, runs or text.

Call clear before leaving the page or replacing results. Withdraw the book and clear all UI
references before focus loss, removal or publication change, even with no scheduled draw.
Use the same authority check with SignedNotebook.find. No lookup, queue or replay during
removal. After the exact child terminal and its acknowledgement, rebuild from verified
originals and require a new press. Reader retirement never ends the writer's lifetime. Actual session authority,
Compose, TalkBack and the P35.10 cross-team review remain open.

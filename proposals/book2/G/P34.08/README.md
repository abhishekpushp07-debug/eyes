# P34.08 · One date in any year

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Targets JVM 17 with warnings as errors. Run `bash check.sh LIB KERNEL INDEX SERIALIZATION` with
the inputs named in P34.07 to include the projection in bridge/src and its tests. The latter
compiles P34.07 into a separate jar to check the public boundary from surfaces.
Append SEARCH as a fifth argument to include the two-mode host and its tests. Use the
surfaces/src/main/kotlin/studio/surfaces/search directory from the P34.07 input revision
for SearchState.kt, SearchSurface.kt and TimeSearch.kt. The JVM check generates just the
Immutable marker in a temporary directory. Android builds use the real Compose annotation.

For the second time filter, start with an empty DaySearch and call
`replaceRevealed(tokens) { readRevealedRows() }` using the current title's P34.07 DateTokens.
Use one row per revealed field in append order with the original location as target, exact
text and localized source label. Keep the existing one-day window separate. Never populate
wheels from a title-wide inventory.

On each visibility change or restore repeat that call on the active DaySearch. For fields
already tokenized by the host use `replace { readRevealed() }` with hits in the same order.
Read synchronously inside the callback. Both wheels and all earlier actions retire before the read.
An exception propagates with the view empty until a new successful read. A nested restore wins.
If replace returns false, discard the superseded read and render only the current state.
On a slot or branch change call `SearchTimeFilter.reset(freshWindow)` before the read. It clears
ordinary SearchState, retires the date projection and drops the previous day and handles.
Discard the whole visit when no story day is available.

Create SearchTimeFilter with the ordinary window SearchState, a fresh DaySearch with no
displayed groups and the initial TimeSearch. On the UI thread call `useAnyYear()` to
withdraw one-day rows and delayed queries
while retaining recent searches. Use months and days(month) and clear an invalid selection when
the month changes. Call `selectDate(day, month)` for each wheel change including invalid pairs.
Re-enter through selectDate even for the same date. Render displayed after a nested projection
or mode change. Return via `useWindow(nowMs)` to restore the handles and retire all date actions.
Submit a changed day or range using `useWindow(nowMs, current)` from the active window only.
Use TimeSearch.selectDay with the revealed set and TimeSearch.moved for handle limits.
Use one DaySearch per surface visit.
Explicit years come first. The final null heading covers yearless dates then
bare days with no exact match for that field. Announce localized headings. Add no count or emphasis.
Capture the displayed group and row together for open, answer and pin. Pass both to route on the
current projection with the live pair. Returning to a date or restoring the index creates fresh
groups even when rows are shared. For open, pass the original context and sequence to SearchSurface.open.
The host retains question eligibility, confirmation and writer ownership. During a board removal,
reject Find before lookup. Wait for the exact terminal receipt and a fresh press after either outcome.

Synthetic JVM states only. P34.07 and P34.01 remain draft dependencies. Android panel wiring
for P21.04 and P21.05, raw field extraction, original mini, navigation, localization and
DaySearchShots remain open.
Keep the P25.25, owner GO and approved immutable P26.01 baseline holds.

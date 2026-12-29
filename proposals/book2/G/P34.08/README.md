# P34.08 · One date in any year

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Targets JVM 17 with warnings as errors. Run `bash check.sh LIB KERNEL INDEX SERIALIZATION` with
the inputs named in P34.07 to include the projection in bridge/src and its tests. The latter
compiles P34.07 and the draft engine adapter into a separate jar to check the public boundary
from surfaces. The engine test fixture supplies synthetic fields only. Exclude it from production.
Append SEARCH as a fifth argument to include the two-mode host and its tests. Use the
surfaces/src/main/kotlin/studio/surfaces/search directory from the P34.07 input revision
for SearchState.kt, SearchSurface.kt and TimeSearch.kt. The JVM check generates just the
Immutable marker in a temporary directory. Android builds use the real Compose annotation.

Start with an empty `DaySearch<RevealedDateField<C>>` for each visit. On a rebuild the engine
uses `SearchIndex.rebuildWithDates(revealed, tokens)` with the exact append-ordered sequence
of visible SearchEntry and text pairs and the current P34.07 DateTokens. Each original field
is scanned before ordinary search folds its punctuation. Only matching fields keep their
original text and location. Never pass a title inventory or previously folded words.
The target compares by context, sequence and field so a repeated bare day at the same
location stays suppressed without losing a distinct pin description at the same sequence.

Use `dates.replaceFields(localizedLabel) { readCurrentRevealedFields() }` with the second
component of that same rebuild on every visibility change or restore. Bind the ordinary
index only if that same read is current. The target carries context and seq for navigation.
The provisional source mapping groups history, captions, transcripts, pills and narration
with messages, file names with paper lines and both pin fields with pins. Confirm these
categories and localized labels with the host. Legacy row callers can still supply
`replaceRevealed(tokens) { readRevealedRows() }` with unmodified fields.

Read synchronously inside the callback. Both wheels and all earlier actions retire before the read.
An exception propagates with the view empty until a new successful read. A nested restore wins.
If replace returns false, discard the superseded read and render only the current state.
On a slot or branch change call `SearchTimeFilter.reset(freshWindow)` before the read. It clears
ordinary SearchState, retires the date projection and drops the previous day and handles.
Discard the whole visit when no story day is available.

Create SearchTimeFilter with the ordinary window SearchState, a fresh DaySearch with no
displayed groups and the initial TimeSearch. On the UI thread call `useAnyYear()` to
withdraw one-day rows and delayed queries while retaining recent searches.
Use months and days(month) and clear an invalid selection when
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
for P21.04 and P21.05, the live reveal producer and retained history, incremental updates,
original mini, navigation, localization and DaySearchShots remain open.
Keep the P25.25, owner GO and approved immutable P26.01 baseline holds.

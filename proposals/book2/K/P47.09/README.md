# P47.09 · A season of history on a small phone

From a checkout run `bash proposals/book2/K/P47.09/run.sh lib build-history` or from
an extracted checkpoint run `bash K/P47.09/run.sh lib build-history`. Use a fresh
output directory, JDK 17+ and the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. The isolated
runner supplies the two-field TimelinePosition declaration from Timeline.kt at base
5318a2bce38e7d2a08aaed51390d89613e977155. The module uses the existing type.

Use one serialized owner and one HistoryWindow per open conversation. Pass only a
revealed, append-only snapshot. Read pages by oldest-first ordinal and share the
underlying item references. Before paging capture ordinalAt(firstVisibleIndex)
and its pixel offset. Apply the returned index and offset to the reverse timeline.
Call `window.trim()` on row pressure or before replacing history, including a
same-length replacement. Reuse a captured ordinal and pixel offset only for the
same history. Supply a fresh anchor when changing snapshots. A trim, close or newer
valid focus during a synchronous read invalidates the old request. A late page
returns no position. An interruption still propagates. Only a current failed read
clears partial rows, so a replacement keeps its pages. This assumes one serialized
owner and ordinary immutable page lists.
Close with a compact preview and discard the window when leaving the conversation.

The host maps Lite, Floor, Mid and Reference to provisional pages of 24, 48, 72 and
96 rows. The window retains at most two pages. Stream each revealed row once to
SeasonIndex on the same serialized owner. A newer rebuild supersedes a pending one
even if the replacement fails. A trim during input limits that build to the smallest
requested payload, including a trim as the sequence ends. A fresh build needs fresh
growth approval. An interrupted source still propagates its exception.

Queries match a single whole token after locale-independent lowercasing. If a callback
releases or replaces the index, delivery stops and find returns false. Discard any
hits from a failed query and retry with the current index or uncached search.

Four added tests use synthetic rows. A single one-byte token and one hit need 17
bytes. Pressure to zero or 16 bytes prevents publication. Exactly 17 bytes fit.
The tests also cover successful and interrupted replacement and invalidation while
streaming matches.

The 2,999,936-byte cap and bytes() measure the retained encoded array payload only.
Transient reconstruction maps, JVM overhead, layout caches and engine history require
separate measurement. Chat has no direct platform dependency. The host must connect
bytes() and trim() to the P47.05 search pool, reserve growth and handle pressure.

The synthetic fixture models P47.15 chat counts only, with 3,050 rows in one thread
and 50 in each of 39 others. Its variable-height pixel model does not measure Compose.
The actual stress title, real layout restoration, P17.22 heap, P35.04 lazy rebuild and
P47.05 integration remain open. Keep P25.25, owner Book 1 GO, approved immutable
P26.01 and P42.25 GO on hold. No formal acceptance or device evidence.

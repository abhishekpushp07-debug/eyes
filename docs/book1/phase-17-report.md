# Phase 17 · Conversation timeline

**Live acceptance remains blocked.** The engine and chat module passed 47 focused JVM and Robolectric checks. The benchmark module and its AndroidX instrumentation target assembled. The scenario still needs the profileable player and its 2,000-row route. The checks used Foundation LazyColumn, synthetic revealed rows and local styles.

## Measured results

| Check | Local observation |
| --- | --- |
| One reveal after 2,000 messages | 1 row composed and measured, 0 neighbours composed |
| Receipt change | 0 compositions and 0 row measurements |
| Typing begins | 1 composition for the typing row |
| Scroll in 199 ten-row viewport steps | 1,990 compositions, 1,990 measurements, 0 outside the window, 0 full-list measurements |
| Glyph measurements | 3,820 hits in 4,000 lookups, or 95.5%, with 120 repeating bodies and 60 timestamp values |
| Retained JVM heap | 649,088 bytes median over five paired samples, 649,840 bytes maximum. Includes 2,000 synthetic items, 36 cached rows and 128 shaped texts. Excludes the unavailable engine items and native graphics |
| Large and awkward type | 21 native geometry and pixel-containment checks passed at scales 1.0, 1.3 and 1.5 |
| Conversation images | 30 local synthetic renders totalling 514,760 bytes. 0 approved production goldens compared |
| History keys | Eleven keys for signed, zero and positive message sequences, dates and an unread boundary. Zero collisions |
| Selection | Three distinct targets of at least 48 dp at 1.5× type on a 280 dp viewport |
| Emoji | The release library scan found zero bundled fonts. The merged manifest retained lifecycle and profile startup and removed only the automatic emoji initializer |
| Device frame time and jank | Both physical tiers pending-device. The frame report parser passed 5 tests |

The list measures text before a message is needed and reuses those measurements while they are cached. A bubble draws its shape, text and time together. A new message updates the end of the conversation. When the reader is looking back, the list keeps the visible message at the same pixel offset. The tests kept their original thresholds.

One early heap reading was negative during class loading. The current test warms a full fixture, then records five paired empty and populated readings. It checks the largest delta against 6 MB and rejects an inconclusive median. Real engine objects must still be included before accepting the memory budget.

## Remaining verification

Connect the production revealed query, text cache, design tokens, director and thread selectors. Run the approved screenshot matrix privately. The physical scroll budgets and benchmark launch requirements are in [the benchmark guide](../benchmarks.md). Run the complete gate on a clean clone after reconciling the prerequisite ledgers.

## P09 integration

Real session signals now drive typing and receipt layers. Six focused replacement and frame cases include measured message bounds, hesitation, a pixel match after 160 ms and reduced motion. The registered thread, production references and combined memory budget are still pending.

## Additional verification after P12.25

Mixed prefetch preserved receipt space through a second generic warmup with zero extra text measurements. The paired JVM samples over 2,000 engine bubbles retained 36 cached rows and 128 texts. All reversed items retained engine identity. The median difference was 766,848 bytes. The largest was 782,824 bytes against 6,000,000. Native rendering allocations are outside this measure.

A mounted native receipt changed 38 pixels on delivery and 76 on read. All changes were within the glyph. No extra row measurement or recomposition was observed. The installed render trace, approved frames and device checks remain open.

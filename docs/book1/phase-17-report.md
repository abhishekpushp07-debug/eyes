# Phase 17 · Conversation timeline

## Integrated conversation check

The conversation reads the revealed prefix in reverse display order. It measures each new line once. A single drawing pass uses the stored measurements to paint the bubble, sender, text and time. The list keeps the message the reader is looking at in place when a new message arrives. A count above the composer takes the reader to the first new row.

| Measured case | Result |
|---|---|
| Append to 2,000 rows | One new composition and one measurement |
| Delivery change | No row compositions or measurements |
| Typing change | One composition, for the indicator |
| Scripted scroll | 1,990 compositions and 1,990 measurements, all inside the allowed window |
| Text reuse | 3,820 hits in 4,000 requests, or 95.5% |
| Retained JVM heap | Median 507,992 bytes, maximum 527,384 bytes across five paired samples, against 6,000,000 bytes |
| Engine references | 2,000 shared rows, 36 cached layouts and 128 cached texts |
| Full conversations | 30 images, 516,103 bytes |
| Difficult layouts | 21 images for seven cases at 1.0×, 1.3× and 1.5×, including a 280 dp split window |

The Compose performance review traced the hot list, draw and gesture paths. Each bubble keeps its own drawing state. The time and receipt layers can change independently. Swipes and photo taps now query current placement when the gesture starts. Albums measure each tile once. The loop player receives half-visibility changes directly and ranks clipped fractions only while two or more clips qualify. The viewport measures the available conversation width once for its rows.

The 39 targeted album, loop, photo and swipe checks passed. The scroll controller uses the visible offsets measured at the bottom to count short rows that have already left the screen. A whole 80 dp row and a 40 dp offset still follow an arrival. One more dp leaves the reading position intact.

The first six Episode 1 captures ran before the revealed rows arrived. The host now waits for a measured message action before capturing the direct and group routes. A second worker reviewed all six corrected images, 24 scripted conversations and 21 typography cases. A fresh comparison of all 51 references passed.

The performance thresholds are unchanged. The heap measurements cover retained JVM objects and exclude native graphics. Physical frame time and jank on both device tiers remain pending-device.

The [benchmark activity](../../app/src/benchmark/kotlin/studio/app/ChatScrollActivity.kt) mounts a synthetic 2,000-row conversation at the midpoint, leaving room for five flings each way. The activity and sample conversation use only the benchmark variant. The ordinary debug and release sources contain neither the action nor the list tag. The five frame-report parser cases passed. The [device guide](../benchmarks.md) gives the installation and measurement steps.

| Device | P95 budget | Jank budget | Measured result |
|---|---:|---:|---|
| Floor at 60 Hz | 16.6 ms | 1% | pending-device |
| Reference at 120 Hz | 8.3 ms | 0.5% | pending-device |

<details>
<summary>Earlier verification and the dependencies at the time</summary>

**Live acceptance remains blocked.** The engine and chat module passed 47 focused JVM and Robolectric checks. The benchmark module and its AndroidX instrumentation target assembled. The scenario still needs the profileable player and its 2,000-row route. The checks used Foundation LazyColumn, synthetic revealed rows and local styles.

### Measured results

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

### Remaining verification

Connect the production revealed query, text cache, design tokens, director and thread selectors. Run the approved screenshot matrix privately. The physical scroll budgets and benchmark launch requirements are in [the benchmark guide](../benchmarks.md). Run the complete gate on a clean clone after reconciling the prerequisite ledgers.

### P09 integration

Real session signals now drive typing and receipt layers. Six focused replacement and frame cases include measured message bounds, hesitation, a pixel match after 160 ms and reduced motion. The registered thread, production references and combined memory budget are still pending.

### Additional verification after P12.25

Mixed prefetch preserved receipt space through a second generic warmup with zero extra text measurements. The paired JVM samples over 2,000 engine bubbles retained 36 cached rows and 128 texts. All reversed items retained engine identity. The median difference was 766,848 bytes. The largest was 782,824 bytes against 6,000,000. Native rendering allocations are outside this measure.

A mounted native receipt changed 38 pixels on delivery and 76 on read. All changes were within the glyph. No extra row measurement or recomposition was observed. The installed render trace, approved frames and device checks remain open.

</details>

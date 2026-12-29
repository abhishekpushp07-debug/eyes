# P34.20 · Grouped board and picker

Run `bash check.sh LIB KERNEL` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest
Core 1.3. Supply the kernel/src/main/kotlin/studio/kernel directory from
5318a2bce38e7d2a08aaed51390d89613e977155. Targets JVM 17 with warnings as errors.

Build a hot BoardScale from the current visible, deduplicated newest-first selector. Preserve
existing episode, conversation and mine filters. Use the original grant key and story day for
each pin. A stack is one paper pin here. Let its own P34.10 picker expose eligible files. Rebuild
on every change to the selector. The local index uses kernel Fold over titles and descriptions.
Combine selected kinds by union, then require every typed prefix across the two text fields.
An empty selection or query adds no restriction. Keep grant order without usage data.

Render each Day as a sticky heading and a lazy two-column grid with stable pin keys. Request
images only for composed cards at measured pixel bounds through the host's sized decoder.
The picker opens on view().picker. Bind the same filters to the sheet controls. Keep recents,
interaction-local eligibility and single-tap confirmation with the live P20.09 picker.
Preserve existing writer ownership and terminal receipt rules.

P20.09 gives the 16 ms first frame proxy. The synthetic JVM check measures only hot data access
and each typed prefix with 60 pins after five warmups. It reports median and p95 of 21 samples
and checks p95 against 16 ms. This excludes initialization, composition and image decoding.
P20.22 calls for a ten-run device benchmark. No device numbers are inferred here.

P34.10, P20.06 and P20.09 host wiring, real selectors, Android sticky headings, virtualization,
sized decoder, actual composition, BoardScaleShots and device benchmarks remain open.
Keep P25.25, owner GO and approved immutable P26.01 baseline holds.

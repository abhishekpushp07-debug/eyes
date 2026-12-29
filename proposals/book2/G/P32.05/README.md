# Clock source binding

Run `bash check.sh LIB KERNEL` with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest 1.3
in LIB, JDK 21. KERNEL is kernel/src/main/kotlin/studio/kernel at
5318a2bce38e7d2a08aaed51390d89613e977155.

Pass the selected source kind, resolved ID and optional label key for each lane. Resolve from a single
visibility snapshot. Return one mark per timed table row using its original one-based row number.
Use a null row for single dots and preserve the requested photo time. A missing capture has no fallback.
Bars are row answers. Only dots supply interval ends. Identical endpoints denote a point.
The parser, visibility catalogue, P32.04 drawing and hit testing, and chapter checks remain open.

## Opt-in choice reader

Run `bash binding.sh LIB BASE CORE`. BASE is the technical tree above. CORE is serialization-core 1.10.0.
Keep P26.11, P31.02–04, P31.08 and P31.14 beside this folder. The runner applies the four existing
reader changes and Lanes.patch in scratch, then compiles clock, document, scan and proof bindings together.
It uses the positioned JSON and TOML fixtures from P31.03. The normal scalar reader still rejects arrays.

Use BindingFile.readWithLanes and call clockChoice on each choice before scalar clock resolution.
A null success alone delegates. Retain option order and empty target groups. The draft accepts
`artifact = ["log(a)", {source = "pin(b)", label = "lane.b"}]` with present = "tool" and tool = "clock".
Pass full message(...) expressions through the existing anchor resolver for messages and photo times.
The resolver must reject malformed, unknown or hidden selectors. Other sources use a bare ID.
Supply one visibility snapshot. A day-spanning clock rejects an ambiguous wall time even when both dots
are visible. Rows retain one-based source IDs. This checks synthetic choices only. Actual TOML parsing,
anchor resolution, option lowering, cross-option collision checks, emitted IR and chapter evidence remain open.

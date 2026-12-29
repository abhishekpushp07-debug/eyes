# Reading targets from resolved anchors

Run from the repository root at 5318a2bce38e7d2a08aaed51390d89613e977155 using JDK 21.
Set LIB to the cached Kotlin 2.5.0 embeddable compiler and runtime jars with kotlin-test,
kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3. Set SERIAL to kotlinx-serialization-core-jvm 1.10.0
and READING to the absolute proposals/book2/G/P26.05 directory at d90b4002613b5229339493a7b3a1ba4afe589f2b.
Run `bash proposals/book2/F/P26.06/check.sh`. The G draft is read locally and compiled alongside the pinned model.

Call bind once with all reading expressions of a single choice after validating option indices.
Pass a strict resolver for canonical message, event, line, file, app and pin anchors. It must verify
syntax and identity, prove reachability and panel support, and supply every displayed candidate.
The returned option map contains model targets. Missing indices stay absent. No pack version is assigned here.

Open work includes real anchor resolution, mixed legacy choices, tool restrictions, TOML integration,
dedicated diagnostic codes, serialization, the reader and episode evidence. LOG_ROW stays on hold.

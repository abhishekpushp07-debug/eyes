# Reading targets from resolved anchors

Run from the repository root at 5318a2bce38e7d2a08aaed51390d89613e977155 using JDK 21.
Set LIB to the cached Kotlin 2.5.0 embeddable compiler and runtime jars with kotlin-test,
kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3. Set SERIAL to kotlinx-serialization-core-jvm 1.10.0
and READING to the absolute proposals/book2/G/P26.05 directory at d90b4002613b5229339493a7b3a1ba4afe589f2b.
Run `bash proposals/book2/F/P26.06/check.sh`. The G draft is read locally and compiled alongside the pinned model.

Build one fromTimeline snapshot with every message and system line in the question's scope.
The caller supplies path and panel evidence, resolved thread IDs, canonical clocks and a
strict directory resolver for file, line, app and pin anchors. System events stand alone.
The literal prefix and optional clock must identify one row. The complete folded display
must also distinguish that row within the thread.

After validating option prefixes, call bindChoice once with the ordered script source refs,
all decoded overrides (including empty lists), the declared tool and its inferred default.
An absent override retains fallback. Repeated targets keep their first spelling. Gather mode
rejects mixed forms, including secondary targets. No pack version is assigned here.

Open work includes the real AST and directory adapter, mixed legacy choices, TOML integration,
dedicated diagnostic codes, serialization, the reader and episode evidence. LOG_ROW stays on hold.

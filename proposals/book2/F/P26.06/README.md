# Reading targets from resolved anchors

Run from the repository root at 5318a2bce38e7d2a08aaed51390d89613e977155 using JDK 21.
Set LIB to the cached Kotlin 2.5.0 embeddable compiler and runtime jars with kotlin-test,
kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3. Set SERIAL to kotlinx-serialization-core-jvm 1.10.0
and READING to the absolute proposals/book2/G/P26.05 directory at d90b4002613b5229339493a7b3a1ba4afe589f2b.
Run `bash proposals/book2/F/P26.06/check.sh`. The G draft is read locally and compiled alongside the pinned model.

Build one fromDirectory snapshot with the complete timeline and resolved file, line, app
and pin facts. Supply accurate panel and reachability evidence. Duplicate facts for an ID
make it unusable. Lines use positive one-based decimal numbers. Use the resolved thread ID
for the context in event(context, "prefix"). The prefix must be literal and contain a
nonempty folded key. This additional restriction excludes punctuation-only anchors.
The full folded display must distinguish the row within its thread. Events stand alone.

Pass the pinned AST Choice and all decoded option rows to bindChoice with the declared
and inferred tool. Every at prefix must uniquely identify an original label. A null
targets field preserves fallback, an empty list clears it and nothing() binds a deliberate
empty answer. Bind all options together to detect shared answers and mixed gather forms.

Open work includes wiring the validated reader, extraction of path and panel facts, mixed legacy
targets, dedicated diagnostics, serialization and episode evidence. LOG_ROW stays held.

For a validated linear episode AST, call bindAt with the physical choice index and
resolved thread and panel context for every message and event, including later items.
A message qualifies for a phrase only if it precedes the choice and its innermost
branch still encloses that choice. Separate branches with the same predicate are
conservatively independent. This check assumes ordinary sequential delivery, with
no deferred staging or jumps. File reachability and external timeline history still
require compiler evidence. A malformed branch structure or missing context fails closed.

Use ReadingBinding.decode only on a choice block after BindingFile validation. Supply its
zero-based table index and the matching TomlSource.lines from the same parse. Pass the
result to bindAt or bindChoice. The decoder keeps absent targets distinct from an empty
array and reports individual array item positions when present. It does not interpret
timeout, speech or skip markers. Preserve the existing InteractionBinding checks.
The reader still needs to expose the original positions alongside validated blocks.

The isolated check uses the BindingBlock declaration and P29.18/check/isolated from
e70f5520508c4f4d6886f2e03982ff10c8fddb7c with Python 3.11+ tomllib for synthetic option
tables. Tests supply position maps. Full Tomlj parsing and schema validation are pending.

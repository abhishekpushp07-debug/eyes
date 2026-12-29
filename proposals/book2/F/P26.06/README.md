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

Open work includes connecting the interaction compiler, extraction of path and panel facts, other legacy
targets, dedicated diagnostics, serialization and episode evidence. LOG_ROW stays held.

For a validated linear episode AST, call bindAt with the physical choice index and
resolved thread and panel context for every message and event, including later items.
A message qualifies for a phrase only if it precedes the choice and its innermost
branch still encloses that choice. Separate branches with the same predicate are
conservatively independent. This check assumes ordinary sequential delivery, with
no deferred staging or jumps. File reachability and external timeline history still
require compiler evidence. A malformed branch structure or missing context fails closed.

Apply BindingFile.patch only in a temporary compiler copy. The check script does this
automatically with patch. Call BindingFile.read once and map ReadingBinding.decode over
its successful result. Each list belongs to the choice at that physical table index,
including choices with no overrides. The reader snapshots positions with the validated
tables. The decoder needs no additional read or position map. BindingFile still reads
header comments separately. Pass each list to bindAt
or bindChoice and retain InteractionBinding for speech, skip and timeout checks.

The isolated check compiles the full patched BindingFile with the P29.18/check/isolated
adapters at e70f5520508c4f4d6886f2e03982ff10c8fddb7c. Python 3.11+ tomllib handles
synthetic tables. check-fixture.kt supplies positions only for the test layouts.
To exercise the pinned TomlSource instead, set TOML_CP to the existing module classpath
for Tomlj, its runtime and kotlinx-serialization-json. This mode remains unverified.

A choice may mix direct message, file, line, pin and app references with reading forms.
Use bindAt or fromDirectory so the same inventory resolves both. A direct target and its
panel or phrase are distinct. Two prefixes identifying one direct message share one
answer and cannot belong to different options. Gather-only cross choices still reject
direct targets. Other legacy forms require the existing target compiler. Rows remain held.

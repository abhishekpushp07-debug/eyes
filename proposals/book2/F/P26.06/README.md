# Reading targets from resolved anchors

Use JDK 21 at the repository root. Set LIB to the cached Kotlin 2.5.0 embeddable compiler
and runtime jars with kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3.
Set SERIAL to kotlinx-serialization-core-jvm 1.10.0 and READING to the local module root
containing script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt.
Run `bash proposals/book2/F/P26.06/check.sh` with Python 3.11+ and patch available.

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

Row targets are unsupported. The isolated tests use synthetic tables and local adapters.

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

A choice may mix direct message, file, line, pin and app references with reading forms.
Use bindAt or fromDirectory so the same inventory resolves both. A direct target and its
panel or phrase are distinct. Two prefixes identifying one direct message share one
answer and cannot belong to different options. Gather-only cross choices still reject
direct targets. Other legacy forms require the existing target compiler. Rows remain held.

For a reading choice with resolved context, bySource returns the sparse map consumed
by Overrides.targets. Preserve empty lists here. The legacy Binder drops them when
copying targets, which would silently reinstate a fallback. Unmapped options retain
their script pins or positional pick during lowering. Inherited pins participate in
the same ownership check as explicit pins. No option can overwrite a duplicate
source reference. These rules apply to the reading path only. Existing clock and
comparison handling remains separate.

For a resolved inventory, call readChoice with the zero-based physical table index,
the compiler anchors, the prompt-to-tool lookup and a callback to clocks.resolve(choice, parser).
Use the returned choice and source map together. InteractionBinding validates every row before
dispatch. Ordinary choices retain clock processing and the legacy nonempty filter. A reading
form switches the whole choice to sparse reading overrides. A comparison, artifact or claim
mixed into that choice is unsupported and fails closed.

The dispatch tests compile InteractionBinding and the CheckedChoice declaration. They use a
single-choice anchor fixture, a mode enum and a synthetic legacy callback. They do not run
the full clock resolver, season compiler or an episode.

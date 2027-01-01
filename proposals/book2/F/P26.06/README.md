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

Call ReadingBinding.readChoices with a validated BindingFile, compiler Anchors, resolved
documents and a function that supplies a complete reading inventory for each question.
Consume the returned list in physical order. Index choices by item.ref and copy every
targets entry, including empty lists. An invalid table or duplicate choice prevents
publication of the entire list. Ordinary choices use ClockBinding and TargetBinding,
including comparison and cross validation. Reading overrides may not be combined with
a comparison, clock artifact or claim.

For sequential ASTs with resolved thread contexts use readEpisode instead. Supply the
source refs of messages with panels and a per-question function for resolved directory
facts. The compiler uses each selected question's physical position for branch scope.
For repeated prompts, select by thread and nth. Table order controls the result order
and diagnostic lines only. A missing context, ambiguous prompt or unreachable phrase
rejects the batch. Use readChoices with an external inventory for non-linear staging.

The isolated check compiles the pinned Anchors, InteractionBinding, ClockBinding,
TargetBinding, CrossBinding and CompareBinding. The season, context map, pins,
vocabulary and empty directory are fixtures. File and info clocks, production
serialization and season compilation remain outside this check.

To reproduce the season check, supply a stale pin fact for a removed pin alongside
a current file in a set, then use the same pin as a direct target on a reading row.
Both readEpisode and readChoices check explicit pins against the season and the
written ID before returning the batch. A directory alone cannot certify membership.
The standalone bind helpers have no season and require a validated directory.

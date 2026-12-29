# Clock and list moves

Run `bash check.sh LIB BASE CORE` with adjacent P26.05 and P26.22 drafts. Use JDK 21, Kotlin
2.5.0 compiler jars including kotlin-test and kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3
in LIB. BASE is the technical checkout at 5318a2bce38e7d2a08aaed51390d89613e977155.
CORE is kotlinx-serialization-core-jvm 1.10.0. The test compiles the pinned Choose and Submit
constructors without serializers, simulator types, reading models and the directional matcher.

Build ForensicMoves for one open interaction with a per-occurrence seed. Resolve a proposed
target to the original zero-based option on that snapshot, including tried answers. Return
null only for an actual miss. The host test passes the pinned matcher. The simulator still
needs a public engine resolver. Supply all currently selectable dots or stable column rows.
Use lanes or lists once for this view. The output is the bot's candidate list for the tool.
Use openWhileViewing to choose between opening the item and waiting for fallback.

Listed moves have priority. At most 96 seeded candidates are examined for spare slots in the
24-move budget. Record moves.size, overflow, unavailable and misses. A zero miss count gives
no miss evidence. Multi-day time submissions require a dated target. Real
two-tie transitions, real stage timing, commit behavior, mini and VM campaigns remain open.

Use ForensicMoves.inspect with one immutable pack, Step and a view of selectable rows from that step.
The view callback must return null unless the current presentation is the authorized lanes or lists tool.
Derive reasons from the same verified lowering. Never pass a previous publication of the same question.
Pass the approved list-only reasons keyed by interaction and option from this pack. A targetless
option needs a nonblank reason to become Input.Choose. An explicit Nothing remains Input.Submit.
Count missing reasons as unavailable. A reason for a bound or absent option at this question
invalidates the view. Bot policies receive Move<Input>, with both kinds sharing the same limit.
For commit mode, inspect forks Vm.apply for each move. A bound answer must leave the question,
including a wrong pick. Misses must preserve the open choice and tried options. Treat null,
overflow and unavailable options as incomplete coverage. This check uses the adjacent P26.22
fixture pack and world, and a controlled reducer behind the pinned VM signature. Only the host
tests access the internal matcher. Real VM execution, binding approval and campaign completion
are separate requirements.

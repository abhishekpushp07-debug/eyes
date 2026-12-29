# Reading moves for one open interaction

Run `bash check.sh LIB BASE CORE` with the adjacent P26.05 model. Use JDK 21, Kotlin 2.5.0
compiler jars including kotlin-test and kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3 in
LIB. BASE is 5318a2bce38e7d2a08aaed51390d89613e977155. CORE is kotlinx-serialization-core-jvm 1.10.0.
The host check extracts the pinned Submit primary constructor without its serializer and compiles
the proposed model with the pinned matcher. The matcher is used only in the host test.

Call ReadingMoves.collect from the simulator for an open reading-only interaction. Use the current
interaction index and tried options. Supply exact, unique revealed item identities in display order,
with text from the selectable item, eligible chips, the actual board capacity and unwrapped panel
targets. Omit ambiguous rows. Leave LOG_ROW phrase selection disabled pending its binding contract.
Discard the batch after each transition. An explicit empty answer is a submission.

Record inputs.size and probes per question. Zero probes means no miss coverage.
Count overflow and unavailable separately as incomplete coverage.
Listed choices take priority over probes. A full board cannot admit a larger set. With two bound sizes
of two and three, expose five chips and try the smaller set plus a third chip outside the larger one.
The test checks this even after the larger option was tried. No tried binding is recycled as a miss.

Return batch.moves to the bot. Let the bot handle an empty list before invoking a policy.
Each listed move keeps the original question
and option indices. Only RIGHT counts as right. Misses have no key, even when option zero is
an explicit empty answer. A target belonging to multiple options is excluded and reported in
ambiguous. Treat that as a binding error. Never transfer this metadata into the phone UI.

The host uses pinned SessionTypes and policies. Live eligibility, VM miss retention,
the original mini and campaign completion remain open. Keep P26.05, P26.21, P11.02 and SIM open.

Use ReadingMoves.inspect with the current pack and Step before invoking a policy. The callback
must take its visible rows from that same step. Only unique identities survive. The cursor and
tried options come from the VM. Every unbound submission runs on a discarded fork of that world.
A null result indicates no valid batch. Record it separately, never as successful coverage.
A fault, closed or switched prompt, or a newly tried option on a miss invalidates the batch.

The same command extracts Block, Step and the Vm.apply signature from the technical reference.
The fixture supplies host lists, a reduced world and a controllable reducer. It verifies
that the adapter detects an illegal transition. Real disclosure, VM behavior and campaign
completion still require integration evidence.

For chat phrase questions use inspectChat with the thread IDs and sequence numbers the player can
select at this step. It reads only current plain text bubbles. A deleted message contributes no
text even if it keeps a lock preview. Two visible messages with the same normalized identity
cannot be distinguished by the target and are omitted. Duplicate occurrences of a displayed sequence number within a
displayed thread invalidate the snapshot. Rebuild the display map whenever the step changes.

The same runner now extracts the pinned Bubble and Deleted declarations. With a sparse checkout
pass the reference root containing Item.kt as argument four. Thread containers are JVM fixtures.
The renderer's actual disclosure map, VM outcome and campaign remain separate checks.

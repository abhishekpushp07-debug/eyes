# Earlier answers

Run `bash check.sh LIB BASE` with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB, JDK 21.
The test compiles the three source roots together for access to internal declarations.

The compiler takes resolved mandatory choice sites and the complete control flow, including bypass and retry edges.
Only pass trusted output from the same lowering. Bind once and pin that issue to the verified pack for the session.
Before showing a prompt, ask the plan for an automatic entry. Feed it through the same advance path as a choice.
The VM supplies its actual current interaction and pure option reducer. Publish the new world and journal together
only on success. Restore rebuilds a prefix from the initial state and checks the cursor at each entry.

This draft uses in-memory snapshots and copies journal prefixes. The synthetic world equality and hash check
does not exercise the engine hash. Pack verification, source parsing, durable journal encoding, full VM replay
and production performance remain open. No pack or journal tag is reserved.

BASE is the technical checkout at 5318a2bce38e7d2a08aaed51390d89613e977155. The host test extracts
Block, Step, Send, Choose and the single-input Journal.append path. World, Emit and list storage are fixtures.
Use ForeseenChoices.bind(plan, pack) with the issue pinned to the verified pack. Call accept for sends or choices.
Publish the returned frame with its emitted
batch and visited indices once. During replay, suppress external delivery. The ordinary journal stores choice references and
the in-memory plan records their causes. Replay verifies each implied reference against the same plan.
A repeated automatic site in one batch fails closed. Page inputs, durable cause tags, full pack execution,
real world hashes and release gates remain outside this check.

The harness extracts the Vm.apply signature and substitutes a pure reducer for its body.
A send can cross a saved boundary without losing the earlier answer. It stays in the VM journal only.
The plan journal records choices and causes. Always restore mixed segments with ForeseenChoices.replay.

Bind once per live session after verifying the pack. A blank or mismatched contentHash refuses
binding before VM dispatch. A frame belongs to that binding, even if another session uses
the identical plan and pack. To resume on a new binding, validate the save against the trusted
pack and issue first, then replay the journal from the correct initial step. A raw Journal
does not identify its source. The JVM pack fixture models header.contentHash and the reducer.
It cannot validate authenticity, saved provenance or the actual pack codec.

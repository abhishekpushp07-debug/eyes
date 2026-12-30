# Stage visibility binding

Place beside P26.11 and P32.09. Run `bash check.sh LIB` with JDK 21 and Kotlin 2.5.0 compiler/runtime jars,
JUnit 4.13.2 and Hamcrest 1.3 in LIB. See docs/bindings.md for the fields.

Run `bash binding.sh LIB BASE [CORE]` with the sibling proposals, the technical reference tree
5318a2bce38e7d2a08aaed51390d89613e977155 and optionally the serialization-core JVM 1.10.0 jar.
Without CORE, GNU sed extracts Body, Op and Document without serialization annotations,
using the same frozen collection helpers. This mode tests the binding logic only.
The synthetic branch test withholds the first grant from the committed set. A grant
on the second branch alone must fail at the stage header. Both grants restore reachability.
The script applies the reader patches in a temporary directory. The source fixture supplies
positioned decoded tables. The legacy and list-only readers still reject viewing fields.

Use readViewingStages with an unambiguous anchor resolver, the complete delivery graph and
conservative site flags from the same lowering. Mark a site unsafe if any path is unsafe.
Include only grants that persist until the stage. Model initial access with a separate entry
grant node. Multiple branches may grant the same target. Errors point to the stage header.
Production TOML, graph extraction, pack output and actual chapter verification remain open.

For an IR-verified main program, readProgramViewingStages takes the pinned
Op list, guaranteed Say/Sys/chat Narrate delivery PCs and committed Grant PCs. It derives successors from
Jump, both JumpUnless edges and ordinary fallthrough. Backward or off-program jumps fail closed.
Do not include a delivery if it may be skipped at that instruction. Supply only grants known to persist. File and thread access remain explicit.
The adapter derives pin names from instructions and checks every path for a previous delivery
even if the first-item flag is false. Use the lower-level reader for other delivery types or
pre-existing pins. The caller must supply completion facts, verify IR and exclude any nonlocal transfers.

An episode-ending Lock has no successor, matching Execution.lock. Its branch cannot
reach a later item and needs no grant for that item. An ordinary Lock falls through.
A stage with no reachable delivery is rejected at its source header.

The focused command compiles DeliveryOrder from ForeseenBinding.kt and its issue
model. Compiling the whole sibling compiler directory also pulls in unrelated
pack and source adapters without their dependencies. Use binding.sh for the
combined reader and delivery graph checks, including the focused tests.

Include delivered chat narration in the delivery set alongside Say and Sys.
A multi-line forwarded narration counts as one delivered operation. A suppressed
narration is absent from the set and cannot establish a prior delivery. The
binding.sh regression checks both paths and rejects a Hold as a delivery.

Run the combined command above for the narration join. In the first arm suppress
the only prior delivery while retaining both grants. Expect FIRST. Restore the
delivery and withhold the second arm's grant. Expect UNREACHABLE at the same
header. With both arms complete, expect one entry showing the default fallback.

For authored anchors pass the same LoweredEpisode's pack.ops and sources.refs to
readSourceViewingStages. Resolve to an exact source position including file and column.
Enter and a message may share that position. Two message instructions there are
ambiguous even when one may be suppressed. Supply guaranteed deliveries separately.
Reproduce with binding.sh using the pinned compiler's Branches.kt. Skip a guarded
message and withhold the opening delivery. The stage after Enter must report FIRST.
Restore the opening delivery and the cue must land on the message, never on Enter.
This exercises branch lowering and synthetic source positions. Full episode
lowering, delivery guarantees and title coverage remain outside this test.

Use readAnchoredViewingStages with Anchors and the corresponding main program and refs.
Only message(thread, optional-clock, "prefix") and event("prefix") select deliveries.
Run binding.sh with the same inputs as above. The pinned Anchors.kt runs against small
context fixtures, outside the proposed module. With a dated message, try
99:99 then omit the clock. The first must fail at the stage header and the second
must select the exact Say after Enter. Event anchors select Sys or Narrate only.
No title, full lowering, or actual delivery guarantee is exercised here.

Call loweredEpisode.readViewingStages with anchors and guaranteed facts from the same lowering.
Run binding.sh as above. The test uses the pinned AST, MediaTags, lowerMessage,
PackTimeline and direct with synthetic inputs. An archived neighbour at the preceding column
has no emitted instruction. Select it and expect SITE. Select the live message and expect PC 3
after Enter. Split it into a forward and caption and expect SITE even if its source position is guaranteed.
The archive omission is supplied by the fixture. EpisodePack, overrides and unrelated interaction
types are stand-ins. The test does not parse a title or prove production delivery guarantees.

Pass guaranteed source positions to LoweredEpisode.readViewingStages, including the target.
Only supply items known to be visible when their instruction runs. The adapter discards
missing, split and delayed deliveries before checking all paths through the resolved program.
In binding.sh put an optional message behind JumpUnless before a common grant and stage.
With Enter and one immediate opening Say at the same position the stage binds at PC 6.
Replace Enter with a second Say or delay the opening and expect BIND_VIEWING_FIRST at line 8.
This checks the supplied guarantees. The runtime visibility policy remains a host input.

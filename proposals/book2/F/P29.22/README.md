# Seeded timeout campaign

Run `LIB=/path/to/jars bash proposals/book2/F/P29.22/check.sh` from the repository root with JDK 21,
the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.

Create one VmDeadlines per episode. It reads positive numeric deadlines and optional onTimeout
indices from the pack's choice directions. The direction key addresses an Ask by operation index.
Timeout addresses it by interaction index. The domain includes questions on unvisited routes.
Omitting onTimeout means a timed skip. Option zero is a real option.

For a VM campaign, supply a host function active that returns the earliest question timer as a pair
of interaction index and remaining milliseconds, or null when untimed. The World overload starts
with Vm.run and commits each accepted input through Vm.apply.

```kotlin
val deadlines = VmDeadlines(pack)
val waits = WaitCampaign(listOf(deadlines.domain), deadlines::expiry)
val policy = WaitPolicy(40, ordinary, deadlines::expiry)
val trace = deadlines.play(start, policy, rng, ::active, vocab)
```

For the Step overload, a host can supply its own validated bindings and transition.
The World overload rejects bindings that disagree with the VM's compiled outcomes.
Both routes reject stale or closed questions before offering an expiry.

Use `boundSeconds(interaction)` when opening a fresh timer from a compiled pack. It reads the
same Ask direction as the coverage key and rejects an independent domain that differs from the pack.
On restore, claim the saved revision and use its remaining budget, including zero.

The simulated wait consumes no wall time. A host running a timer store can supply its own advance
function to elapse and submit at the boundary. The trace returns the last accepted World, starting
and accepted op visits, and the original journal. A rejected input or unchanged World faults the run
without recording that input. An accepted timeout with no subsequent legal move is a soft lock.
A fault or budget stop also fails the campaign. Keep the first failure for its full journals.
The wait report identifies the first stop, episode, run and seed.

Use `playStored` for a host that stages inputs before publishing a save. Return
`Publication.Committed(step)` after the input, clock and resulting Step become visible together.
Return `Publication.Refused` only when the staged transition could not be published. A stale
timer claim or VM error returns `Publication.Fault`. Only a refusal retains the Step needed
to retry. The ordinary `play` overloads still return a RunTrace and treat errors as faults.

To restore, capture the saved visit and committed journal together. Keep the last StoredRun. With the same
compiled pack, `rebuild` runs the original starting World through the committed inputs in memory.
Its clock callback restores the recorded story time before each Timeout. Replay has no publication
or cue side effects. At the end, `stillCurrent` must compare the live save with that entire checkpoint,
including revision, remaining time and closing minute. Discard a stale reconstruction. Pair the
rebuilt Step only with the captured timer and still compare it atomically when claiming ownership.
A host that already restored the full Step can use it directly.

Pass that Step, journal, previous StoredRun, policy and original episode seed to `resume`.
Each StoredRun retains the original episode seed. A different seed, including an already advanced
cursor, is rejected before offering a timer or drawing a move, even with an empty journal.
Resume compares the pack content hash, compiled timeout options and seconds, and the host's deadline
domain. Replaying a journal alone can leave the same Step when the next timeout has changed.
It also compares the complete Step, including block, emits and visits, and checks the journal and
budget before offering a move. The required claim callback compares and claims the captured visit
atomically with respect to every writer. Submit through that timer. Capture each new checkpoint
inside the same transaction that publishes its move. The next offer calls claim again against this
checkpoint, including when the Step looks unchanged to the timer host. Never use a later live read
as the expected save. An untimed host can check the checkpoint without claiming a timer.
A terminal Step or a depleted budget skips the next claim. A replacement before the first claim
rejects resume. Losing a later claim faults the run, keeping the accepted prefix and leaving the
other owner's visit untouched. Clear any unused timer handle when the run exits, including when
the policy returns an invalid move and advance never runs. Fresh runs retain their existing behavior.
At submit, check the offered World and timer ownership under the same writer lock as publication.
Another controller may have completed the same input while the policy was choosing. Return
`Publication.Fault` in that case. The other controller's journal and ending belong to its own run.
Fresh runs use the bot's default limit unless given a budget. Each StoredRun keeps the total
input limit. A retry inherits it and may lower it as far as the committed journal length.
After a refusal the same policy draw and committed prefix remain available for the next retry.
Only committed moves use the budget. Observe the recovered trace once. An already reported
failure still fails its campaign.

For performed events, call actions.withExpiry(input, remainingMs, expiry) once for the earliest timer.
Use the saved remaining budget after restore. Pass the same episode-local input classifier to
withExpiry, WaitPolicy and coverage. An unknown expiry input, a second expiry or a negative budget
is rejected. With no active timer, keep the ordinary list and seed. Suspend play while paused.

Positive time keeps ordinary actions in order. The wait percentage applies when an action is legal.
Zero time or an empty ordinary list forces the expiry even at zero percent. Attach an option key only
to an actual timeout option, including zero. Timed skips and performed-event fallbacks have no key.
Only admit the move to the journal after its timer expires and the bound outcome succeeds.

For a season, create one WaitCampaign with the complete set of validated outcomes for each episode
in order. Include bindings on routes that might never be visited. Use the two-argument classifier
to look up bindings by one-based episode and input. Timeout carries only the local interaction
index, so the same input may mean option zero in one episode and a timed skip in another.
Pass observe to Campaign and call report with the resulting CampaignReport.
Keep that report and the first failed run for diagnosis.
For a single episode, WaitCoverage remains available directly.

The season report lists each episode's counts and missed deadline interactions. Counts come from
accepted journal entries. Repeated visits count separately. Choosing an option by hand does not
credit a timeout to that same option. Interaction and event numbers may repeat in different episodes.
Any unfinished run, missing observation or duplicate prevents a successful report. A failed run may
skip later episodes. Observation lets the campaign finish and retain its failure traces.

For a full run from episode entry, call `deadlines.missedAsks(summary, report)` with that episode's
WaitCampaign summary and the same CampaignReport. It annotates every missed interaction without
changing the counts or removing any question. `NO_PATH` means no forward path from operation zero
reaches any Ask for this interaction, even allowing either outcome of every conditional jump.
`UNVISITED` means the graph permits a path but the campaign never visited the Ask. The branch's
flag conditions may still be impossible. `VISITED` means a run executed an Ask for that interaction
without a recorded timeout anywhere in the campaign. Check the offered moves before blaming the
policy. The diagnostic uses main operation indices, including repeated Asks, and stops at ending locks.

The host check compiles the repository's VmMoves, InteractionMoves, Moves, Coverage, Bot and Campaign
unchanged. The VM runs its actual dispatch, cursor, timeout, choice, flag, attempt, stats and ending logic.
The harness replaces persistent collections with read-only Kotlin collections and omits serialization.
Startup, cast, pack container, integer JSON values, query, diagnostics and compiler types are synthetic.
Unrelated input and instruction handlers fail the check if reached. No chat dependency enters sim.
One virtual-time check drives P29.11 and two P29.07 controllers.
The synthetic route uses one timeout to option zero, two performed event fallbacks and one timed skip.
It repeats 200 runs with one and four workers and a changed seed. CHOOSE and TARGET are outcome families
in this fixture. The simulator steps are never VM journal entries.

Two restore checks drive the P29.11 timer against an in-memory store. One millisecond permits
manual option zero or timeout to zero. A refused timeout leaves a saved zero and no journal entry.
Restoring that zero allows only timeout, even with a zero-percent wait policy.

A second synthetic route runs four episodes for 65 seasons with one and four workers. It reuses
identifiers, resolves a legacy skip, revisits a timeout and leaves a manual option's deadline unhit.
A separate two-run check traps the first season at a dead end and finishes the second.

Another 200-run check feeds Step and VmMoves through the P29.11 store. Coverage counts option zero on every
accepted run. WaitCampaign counts only timeout journals and reports the unvisited second deadline.
A tried row retains its physical index. Timed skips have no option key. A saved zero cannot reopen
a closed question. A two-episode campaign checks reused interaction zero with both timeout outcomes.

The Step campaign also exercises an untimed send followed by a timeout, refused and unchanged
transitions, a soft lock followed by a successful run, a fault and budget exhaustion.

The direct VM check drives 200 runs through a forward jump, a committed question and an ending.
It preserves all four source references, including the skipped second question. Additional checks
compare option zero, option one, a legacy skip, a manual zero and an untimed pack. They reject
mismatched coverage, invalid directions and a timeout followed by a missing ending.

On that route the opening VM step visits operations 0 and 2. Timeout and both manual choices
all lead directly to the ending at 3. The VM rejects a timeout for question 1. Its Ask at 1 is
therefore a `NO_PATH` miss even for a policy that always waits. A separate conditional route uses
the kernel's FlagExpr and the VM's JumpUnless. Option zero bypasses question 1, while option one
offers its timeout. Declining the offer keeps a `VISITED` miss and accepting it records a timed skip.
Another route skips the binding's first Ask, then visits a repeated Ask after a non-ending lock.

The combined check drives that same forward jump through P29.11. The in-memory store stages
`Vm.apply` against the candidate clock and publishes the Step, input and timer save together.
For seed 31, each of 200 runs compares its journal, picks, visits, stats, attempts and carry with
the direct VM. The 66 timeouts set the synthetic closing time. The 134 manual choices keep the
opening time. Both resolve physical option zero. The second question remains unvisited.

For a minimal refusal case, start the same route with seven seconds and reject the write after
the VM stages the expiry. The saved timer has zero left. The world, clock and journal stay at the
question and the ending gets no coverage. Restore the timer with a zero-percent wait policy.
The sole input is Timeout. The check repeats for marked zero, marked one and an unmarked skip.
A rejected manual zero at one millisecond instead preserves that millisecond and fences an old tick.
The store fixture uses engine internals in one module and permits one blocking question at a time.

A separate route opens two consecutive Asks for seven and eleven seconds. The 200-run seed 31
campaign reaches both deadlines and compares each stored run with direct VM execution. A timed
skip at the second question earns no option key. The earlier jumping route still misses question 1.

For the refusal case, accept a manual zero or timeout to zero on the first question. Reject the
second expiry after staging the VM result. Its saved remainder stays zero. Superseded timers from
both questions cannot change the committed prefix. Restore with zero wait probability and compare
the journal, World and coverage with an uninterrupted run for marked zero, marked one and legacy
skip. The ending comparison excludes only the empty synthetic Replay placeholder. Mismatched
saves and depleted budgets cannot advance the VM.

A second refusal check copies each committed input and replays it through the VM into a new
store. The fixture records the VM clock for each committed timeout in journal order. Manual
choices and refused writes add no clock. Claim a newer revision
of the same zero, refuse its expiry again, then reconstruct once more and accept one Timeout.
Both first-input variants and all three second-question outcomes match uninterrupted runs.
Losing a revision between offer and submit leaves the newer owner untouched. An illegal move,
a VM input error or an unchanged World cannot authorize a retry. This is in-memory reconstruction.
The fixture retains the previous StoredRun and uses no production save codec.

A separate seed 31 route jumps over question 0. The first timeout on question 1 commits at
minute 120 or 127. The store refuses the timeout on question 2 at minute 140. Replaying by
interaction index used to set the first clock to 140. The rebuilt checkpoint now keeps the
actual minute. One retry then commits option zero, option one or a legacy skip at 140. Only
question 0 remains missed on this route. A missing or extra saved clock rejects replay before
any input, timer claim or write.

A three-question route starts with a two-input limit. After a manual zero or a timeout to zero,
the store refuses the second expiry four times. Each restart copies the journal and retries
without an explicit budget. The second expiry commits once and the third question stays open
at the budget stop. Another check lowers the limit on retry and rejects a later increase
before drawing a move or claiming the timer.

A two-question restore check refuses the first input, accepts it on retry, then refuses the
second expiry in the same retry. Only the accepted input consumes a draw and a budget slot.
Reconstruction preserves the exact one-input prefix and both policy draws match an uninterrupted
run. The final commit reaches the same ending under the original two-input limit. The check covers
manual and timed zero followed by marked zero, marked one or a legacy skip. Substituting an
advanced seed at either refusal leaves the stored revision and journal untouched.

The chained check refuses the first, second and third inputs on successive attempts. Each retry
starts with a copied journal, replays only accepted inputs and uses the original seed. Both advanced
cursors are rejected before offering a timer. Six paths end on the third input and six reach a fourth
question with no budget to offer it. The budget stops remain campaign failures. Each trace matches
its uninterrupted twin. At the third expiry, changing the bound option, duration or pack content hash
rejects the retry even if the reconstructed Step is equal. A separate case changes only the host domain.
Blank synthetic hashes do not establish full pack identity.

During replay of the second committed timeout, the store fixture changes the third timer's revision,
its closing minute, or both. Each change rejects reconstruction before any retry offer or write.
With the original checkpoint, a single retry commits timeout to option zero at the saved minute.

A separate check replaces only the revision, occurrence, remaining milliseconds or closing minute
after replay and before the first offer. The store rejects all four replacements without a claim,
policy offer or staged input. A claim already present before replay remains valid. Losing ownership
after an offer faults the attempt without touching the new owner's revision.

To reproduce the ownership checks, run the command above with JUnit class check.WaitBindingTest.
With seed 31, refuse the first manual zero or timeout, restore, then let a second controller claim
the next eleven-second visit as soon as the first input commits. Only the new controller can finish
that visit. Another check returns an invalid move after claiming a saved zero, then starts fresh on
the same store. The forward jump still misses question 1. Consecutive Asks miss neither question.

Two seed 31 checks let a second controller finish while the retry is still on the stack. If it
commits the offered last timeout before submission, the retry faults with only its first input.
If it takes the third question immediately after the retry commits its second input, the retry
stops at its two-input limit without another claim. With a three-input limit it tries to claim
the third visit once and faults. Neither unfinished trace receives the other controller's ending.

The engine SaveCodec serializes CurrentEpisode and DirectorSnapshot. The inspected records carry
the seed and journal but lack the visit revision, remaining deadline and simulator retry budget.
This fixture does not exercise that codec or reinterpret elapsedHoldMs as a deadline.

Production pack loading and lowering, world startup, real queries, session clock persistence, durable restore,
CLI reporting, mini and Episodes 1–4 remain open. No chapter coverage or title acceptance is inferred.

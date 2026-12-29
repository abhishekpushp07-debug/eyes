# Seeded timeout campaign

Run `LIB=/path/to/jars bash proposals/book2/F/P29.22/check.sh` from the repository root with JDK 21,
the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.

Create one VmDeadlines(pack, sites) per episode from its validated bindings. For the earliest active
question timer, call valid(step, rng, interaction, remainingMs, vocab) and pass the same instance's expiry
method to WaitPolicy and coverage. It checks the binding indices and rejects stale or closed questions
before adding a timeout to the VM move set. With no timer call VmMoves.valid directly.

For a VM campaign use the same bindings to drive the existing Bot, starting from the opening Step.
For example, given a host function active that returns the earliest question timer as a pair of
interaction index and remaining milliseconds, or null when untimed,

```kotlin
val policy = WaitPolicy(40, ordinary, deadlines::expiry)
val trace = deadlines.play(Vm.run(pack, start), policy, rng, ::active, vocab, advance = Vm::apply)
```

The simulated wait consumes no wall time. A host running a timer store can supply its own advance
function to elapse and submit at the boundary. The trace returns the last accepted World, starting
and accepted op visits, and the original journal. A rejected input or unchanged World faults the run
without recording that input. An accepted timeout with no subsequent legal move is a soft lock.
A fault or budget stop also fails the campaign. Keep the first failure for its full journals.
The wait report identifies the first stop, episode, run and seed.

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

The host check compiles the repository's VmMoves, InteractionMoves, Moves, Coverage, Bot and Campaign
unchanged. It extracts the interaction, target, page, input and block types without serialization.
It also extracts the Step, World and Pending data declarations. Read-only Kotlin collections stand in
for persistent collections. Cast, proof rules, pack, query, emits, transitions, diagnostics and
compiler types are synthetic. No chat dependency enters sim. One virtual-time check drives P29.11 and two P29.07
controllers.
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

Production pack loading, world startup, real queries, Vm.run and Vm.apply, durable restore,
CLI reporting, mini and Episodes 1–4 remain open. No chapter coverage or title acceptance is inferred.

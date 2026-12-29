# Seeded timeout campaign

Run `LIB=/path/to/jars bash proposals/book2/F/P29.22/check.sh` from the repository root with JDK 21,
the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.

At a blocked step, enumerate ordinary actions with Moves.valid(). If the host has an active deadline
or performed event, call actions.withExpiry(input, remainingMs, expiry) once for the earliest one.
Use the saved remaining budget after restore. Pass the same episode-local input classifier to
withExpiry, WaitPolicy and coverage. An unknown expiry input, a second expiry or a negative budget
is rejected. With no active timer, keep the ordinary list and seed. Suspend play while paused.

Positive time keeps ordinary actions in order. The wait percentage applies when an action is legal.
Zero time or an empty ordinary list forces the expiry even at zero percent. Attach an option key only
to an actual timeout option, including zero. Timed skips and performed-event fallbacks have no key.
Only admit the move to the journal after its timer expires and the bound outcome succeeds.

For a season, create one WaitCampaign with the complete set of validated outcomes for each episode
in order. Include bindings on routes that might never be visited. Pass its observe method to Campaign
and call report with the resulting CampaignReport. Keep that report and the first failed run for diagnosis.
For a single episode, WaitCoverage remains available directly.

The season report lists each episode's counts and missed deadline interactions. Counts come from
accepted journal entries. Repeated visits count separately. Choosing an option by hand does not
credit a timeout to that same option. Interaction and event numbers may repeat in different episodes.
Any unfinished run, missing observation or duplicate prevents a successful report. A failed run may
skip later episodes. Observation lets the campaign finish and retain its failure traces.

The host check compiles the repository's Moves collector, Bot, Campaign, policy types and RNG.
It extracts EvidenceMatch and the VM's Choose and Timeout declarations without serialization.
Two unused pack diagnostics are stubbed. A separate test feeds expiry moves into P29.11 and two
P29.07 controllers in virtual time. No chat dependency enters sim.
The synthetic route uses one timeout to option zero, two performed event fallbacks and one timed skip.
It repeats 200 runs with one and four workers and a changed seed. CHOOSE and TARGET are outcome families
in this fixture. The simulator steps are never VM journal entries.

Two restore checks drive the P29.11 timer against an in-memory store. One millisecond permits
manual option zero or timeout to zero. A refused timeout leaves a saved zero and no journal entry.
Restoring that zero allows only timeout, even with a zero-percent wait policy.

A second synthetic route runs four episodes for 65 seasons with one and four workers. It reuses
identifiers, resolves a legacy skip, revisits a timeout and leaves a manual option's deadline unhit.
A separate two-run check traps the first season at a dead end and finishes the second.

Full VmMoves.valid enumeration from a pack and world, VM resolution, CLI reporting, mini and the
Episodes 1–4 run remain open. No chapter coverage or title acceptance is inferred.

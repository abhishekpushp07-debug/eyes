# Seeded timeout campaign

Run `LIB=/path/to/jars bash proposals/book2/F/P29.22/check.sh` from the repository root with JDK 21,
the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.

Use one simulation move for the earliest natural expiry at a blocked step. Attach its resolved deadline
option key only for an actual option, including zero. A timed skip has no key. A performed event has a
separate fallback identity. The wait percentage applies when the player also has a legal action.
A sole expiry advances automatically. A step without an expiry keeps the ordinary policy and seed.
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

The host check uses the repository's Bot, Campaign, policy types and RNG. Two unused pack diagnostics
are stubbed. A separate test feeds expiry moves into P29.11 and two P29.07 controllers in virtual time,
using the VM's Choose and Timeout declarations without serialization. No chat dependency enters sim.
The synthetic route uses one timeout to option zero, two performed event fallbacks and one timed skip.
It repeats 200 runs with one and four workers and a changed seed. CHOOSE and TARGET are outcome families
in this fixture. The simulator steps are never VM journal entries.

A second synthetic route runs four episodes for 65 seasons with one and four workers. It reuses
identifiers, resolves a legacy skip, revisits a timeout and leaves a manual option's deadline unhit.
A separate two-run check traps the first season at a dead end and finishes the second.

Production move enumeration, VM resolution, CLI reporting, the held mini fixture and the
Episodes 1–4 run remain open. No chapter coverage or title acceptance is inferred.

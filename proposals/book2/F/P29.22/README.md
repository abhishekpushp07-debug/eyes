# Seeded timeout campaign

Run `LIB=/path/to/jars bash proposals/book2/F/P29.22/check.sh` from the repository root with JDK 21,
the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.

Use one simulation move for the earliest natural expiry at a blocked step. Attach its resolved deadline
option key only for an actual option, including zero. A timed skip has no key. A performed event has a
separate fallback identity. The wait percentage applies when the player also has a legal action.
A sole expiry advances automatically. A step without an expiry keeps the ordinary policy and seed.
Only admit the move to the journal after its timer expires and the bound outcome succeeds.

Create one WaitCoverage per episode from all validated bindings. Record traces in Campaign.observe.
Report every count and the missing deadline interactions after the campaign. A soft lock, budget
exhaustion or rejected move fails the report. Keep the campaign's failure traces for diagnosis.

The host check uses the repository's Bot, Campaign, policy types and RNG. Two unused pack diagnostics
are stubbed. A separate test feeds expiry moves into P29.11 and two P29.07 controllers in virtual time,
using the VM's Choose and Timeout declarations without serialization. No chat dependency enters sim.
The synthetic route uses one timeout to option zero, two performed event fallbacks and one timed skip.
It repeats 200 runs with one and four workers and a changed seed. CHOOSE and TARGET are outcome families
in this fixture. The simulator steps are never VM journal entries.

Production move enumeration, VM resolution, campaign reporting, the held mini fixture and the
Episodes 1–4 run remain open. No chapter coverage or title acceptance is inferred.

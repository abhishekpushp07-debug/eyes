# Photo and message details

Run `bash check.sh /path/to/compiler-libs` with Kotlin 2.5.0, JUnit 4.13.2, Hamcrest 1.3 and JDK 21.

Pass localized labels and already formatted capture rows. Missing or blank capture rows collapse to
one supplied fallback line when there are no facts. Message panels retain their ordinary info rows.

Call open for every opening on the UI thread and dismiss when the panel closes. Supply an offer only
for the unique displayed item listed by a live interaction. The current lookup must recheck the exact
open occurrence, route and attempt and return null on ambiguity. Replace the owner on a genuine retry.
Share one Attempt object across all panels and owners for the same live attempt.

ACT dispatches at open. CONFIRM returns a single-use action. Both callbacks must validate the attempt
at the writer and map the panel key to the shared model's Details target. Return false only after a
known refusal. A thrown dispatch holds the attempt for reconciliation.

The model bridge, lexicon binding, panel lifecycle in the real host and engine resolution remain open.
The standalone tests use synthetic rows and dispatch callbacks.

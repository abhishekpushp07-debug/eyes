# P44.17 · Title page achievement link

One text action on the signed-in title page opens the platform list on request.
Keep it separate from episode rows and history sheets. No earned data, counts,
profile data, save permission, unlock operation or sign-in action enters the view.
All other surfaces receive no action. Map signed out to false.

Construct EarnedLink with a synchronous read of the current client binding.
Return null when unavailable. Each replacement needs a fresh, stable reference,
including a return to the same client. Read the live binding on every host,
even a retired one. Equality of profile, title or client values cannot authorize
an earlier action.

For a signed-in title observation, capture observedClient **before** starting
the query and pass that exact binding to present when its result arrives.
Bind prepare to the same client. Bind current to the original visit including
profile session, title edition, save revision, catalogue and foreground state.
Both reads must be pure, synchronous and non-reentrant. A missing or stale
observation returns null and leaves the current press alone. Discard obsolete
results before painting. Supply only authoritative navigation and sign-out
events, which retire the action without looking up the client or visit.

On one serialized UI writer, present once per visit and reuse the action across
recomposition. Call leave before departure, sign-out or replacing the host.
Check the binding at display, press and reply. Prepare only after a press.
Deliver the prepared platform command or null on that writer. Open synchronously
without another handoff. Rebind and press again after a failure or a change of
authority.

Run `JARS=/absolute/path/to/jars bash check.sh` with JDK 21, Kotlin 2.5.0,
JUnit 4.13.2 and Hamcrest 1.3. Thirteen synthetic JVM tests cover this presenter.
The P35.06 host and its real client binding, P44.16 wiring, lexicon, Android
rendering, platform adapter and full phone selector audit remain open.

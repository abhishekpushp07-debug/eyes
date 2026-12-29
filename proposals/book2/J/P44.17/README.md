# P44.17 · Title page achievement link

One text action on the signed-in title page opens the platform list on request.
Keep it separate from episode rows and history sheets. No earned data, counts,
profile data, save permission, unlock operation or sign-in action enters the view.
Map unavailable and signed out to false. All other surfaces receive no action.

On one serialized UI writer, present once per visit and reuse the action across
recomposition. Call leave before departure. Retire on sign-out, even if the same
player returns. Bind current to a fresh, never reused visit including profile
session, title edition, save revision, catalogue, foreground state and exact client.
The check must be a synchronous, pure, non-reentrant read. Prepare only after a
press. Deliver the prepared platform command or null on that writer. Open
synchronously without a second handoff. Failure requires a fresh binding and press.

Run `JARS=/absolute/path/to/jars bash check.sh` with JDK 21, Kotlin 2.5.0,
JUnit 4.13.2 and Hamcrest 1.3. Five synthetic JVM tests cover only this boundary.
The real P35.06 host, P44.16 integration, lexicon, Android rendering, platform
adapter and full phone selector graph audit remain open. No live calls.

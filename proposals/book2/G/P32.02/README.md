# P32.02 · Photograph times

Run `bash check.sh LIB KERNEL DETAILS` on JDK 21 with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2
and Hamcrest 1.3. KERNEL contains the Studio kernel Kotlin files. DETAILS is the P26.10 directory.
Exclude fixture/ from all production and module test sources. It contains synthetic host signatures
and a standalone adapter test. The host APIs were inspected at 5318a2bce38e7d2a08aaed51390d89613e977155.

Supply the revealed message key including its photo occurrence, message StoryInstant, lexicon strings
and story time formatter. Pass only non-secret bound capture values. Art's optional sent string is
irrelevant. For a shutter, call PhotoTimes.shutter with the expected PinId and the current revealed
grants. Each grant associates a photo occurrence with the saved instant of a press or fallback.
Exactly one grant must match both pin and occurrence. Otherwise leave the panel closed. Never fall
back to art or substitute the sent time. On restore, reopen from the saved grants.

In the chat viewer, call TitleSession.shutterTimes with a fresh PhotoPage and only the current
playback's saved ShutterLink records. Supply a link only when the pin was granted at the shutter
press or fallback. mediaOrigin checks the revealed bubble. Match its pack, operation, thread,
sequence and page to exactly one link. Read the time only from the matching pinArrival row with
the saved grant sequence. An absent time or ambiguous link keeps the panel closed. Return the
exact PhotoPage from current while attached and null on departure. Remount on a new session frame.
The model keeps P26.10 row order. Partial art shows only its supplied facts. Absent or blank fields
place a single notice in the taken slot. Sent remains present. The device and notice are informational.

Create one panel per opening. Call dismiss on close or replacement, including a change of question.
Use select for immediate picks. For delayed confirmation call prepare with the live DetailsAnswer
attempt on the UI thread. Invoke the returned callback once with the current attempt for this exact
revealed occurrence, or null if stale. A later selection supersedes the previous one. The host still
owns writer validation and submission. Keep whole-panel actions separate. Neither route should
disclose an offer's expected field.

JVM evidence covers synthetic host doubles, grants and two panel content fixtures. P30.15 projects
transient feedback without a story instant. A covered grant can skip that feedback. The adapter cannot
establish the saved association itself. Keep the writer's capture and persistence of that association,
real host compilation, shutter check, P32.01, P26.10, P19.05, binding and lexicon delivery, viewer, submission
and Android SHOT open. Preserve the Book 1 GO, P25.25, owner GO and approved immutable P26.01 holds.

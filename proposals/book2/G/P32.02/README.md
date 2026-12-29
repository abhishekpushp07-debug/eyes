# P32.02 · Photograph times

Run `bash check.sh LIB KERNEL DETAILS` on JDK 21 with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2
and Hamcrest 1.3. KERNEL contains the Studio kernel Kotlin files. DETAILS is the P26.10 directory.
Exclude fixture/ from all production and module test sources. It contains synthetic host and lexicon
signatures and adapter tests. The host APIs were inspected at
5318a2bce38e7d2a08aaed51390d89613e977155.

Supply the revealed message key including its photo occurrence, message StoryInstant, lexicon strings
and story time formatter. Pass only non-secret bound capture values. Art's optional sent string is
irrelevant. For a shutter, call PhotoTimes.shutter with the expected PinId and the current revealed
grants. Each grant associates a photo occurrence with the saved instant of a press or fallback.
Exactly one grant must match both pin and occurrence. Otherwise leave the panel closed. Never fall
back to art or substitute the sent time. On restore, reopen from the saved grants.

In the chat viewer, call TitleSession.photoTimes with the attached SessionPhotos, a fresh PhotoPage
and an explicit source. Return the exact page from current while attached and null on departure.
Remount on a new session frame. mediaOrigin checks the revealed bubble and SessionPhotos.pages
resolves the current pack's image. A date-only archive has no messageTime and cannot open this panel.

Use PhotoSource.BoundArt only for ordinary art. The pinned model's AssetRef.kt defines the date
of PictureDetails as the revealed message date. Keep that date even if Taken is later than Sent.
Ignore the optional file sent clock. Treat an out-of-range taken clock as absent.

For an accepted shutter press or fallback, the grant cursor calls SessionState.shutterCapture
with the playback, bound pin, accepted story instant and exact newly revealed PinDrop. Save the
result once before requesting feedback, including when the shutter is covered. The cursor owns
deduplication. A restored grant can verify a saved capture but cannot create a new one.
At sharing time link the capture to the revealed photo occurrence. Use PhotoSource.Shutter
for every shutter picture, even when the record is missing. Pass the playback that owns the
loaded records and the independently bound pin. Require exactly one link to the pack, operation,
thread, sequence and page. A changed pin, grant sequence or instant keeps the panel closed.

The model keeps P26.10 row order. Partial art shows only its supplied facts. Absent or blank fields
place a single notice in the taken slot. Sent remains present. The device and notice are informational.

Create one panel per opening. Call dismiss on close or replacement, including a change of question.
For immediate picks, mount PhotoFooter with a resolved TitleSession.photoTimes panel and the
current Lexicon. Give visible a side-effect-free check of the exact Info opening and the closing flag.
Render each Line as one control with the viewer's normal touch target when action is present, and
as plain text otherwise. The footer uses the message info keys for taken, sent and device. The
no-capture line comes from the supplied Words. A pick reports the field and exact photo occurrence.
Dismiss the footer when it leaves composition. Never retain line actions across openings.

For delayed confirmation call prepare on the panel with the live DetailsAnswer
attempt on the UI thread. Invoke the returned callback once with the current attempt for this exact
revealed occurrence, or null if stale. A later selection supersedes the previous one. The host still
owns writer validation and submission. Keep whole-panel actions separate. Neither route should
disclose an offer's expected field.

JVM evidence covers synthetic host doubles, grants and two panel content fixtures. The clock test
checks all 1,440 minutes and both adjacent invalid values. To reproduce the earlier failure, restore
the same photo, pin and sequence with a different grant instant. The prior viewer displayed that
replacement time. replayWithSamePinAndSequenceCannotRewriteTaken now expects no panel.
P30.15 at 9c8124617c877fca3cf57ff3628cbf8a97819c92 projects transient feedback without a story
instant. A covered grant can skip that feedback. Actual writer delivery and storage remain open.
The pinned Compose footer still needs to bind these rows in place of its single info string.
Keep real host compilation, shutter check, P32.01, P26.10, P19.05,
binding and lexicon delivery, viewer wiring, submission and Android SHOT open. Preserve the Book 1
GO, P25.25, owner GO and approved immutable P26.01 holds.

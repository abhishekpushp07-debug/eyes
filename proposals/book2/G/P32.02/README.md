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

Keep one ShutterGrants on the session writer per playback. Restore its Saved records from the
same title, pack and save slot as the world. Its persist callback must commit the snapshot and
the corresponding writer cursor atomically. Return true only after commit. A definite refusal
allows retry. If persist throws, the write outcome is unknown and the writer must reopen from
storage. It must never reuse that instance for writes.

For a press or fallback, call accept with the bound pin, accepted story instant and exact newly
revealed PinDrop. Omit feedback when covered. Only the first committed capture can request it.
On an accepted share, call share with the independently bound pin, original grant sequence and
revealed PhotoPage. Both operations reject restored rows. A restored capture can back a new
share, but replaying an old page cannot create a missing association.

Use source(boundPin) for every shutter picture even if recovery failed. The viewer requires one
link to the exact pack, operation, thread, sequence and page. A different pin, grant sequence or
instant keeps the panel closed. A duplicate grant or page, orphaned link or impossible ordering
invalidates the snapshot. Never replace a missing grant with an art or message time.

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

When the same opening accepts both picture and time picks, use that panel for both. Pass the
normalized image coordinates from the P32.01 tap or lift callback to selectRing(x, y), or use
prepareRing(x, y, attempt) for delayed confirmation. Both routes preserve the exact occurrence.
The caller selects a ring without answering. Keep hit testing and submission in their existing
hosts. A time pick retires a pending ring and vice versa, including equal repeat picks. Invalid
points and informational lines leave the existing selection alone. Cancel the gesture detector
on transform changes, and dismiss the panel on replacement so old lifts cannot reach a new page.
Do not require Info or capture data for ordinary image gestures. The session writer outlives the
viewer and owns the accepted grant or share through completion.

JVM evidence covers synthetic host doubles, grants and two panel content fixtures. The clock test
checks all 1,440 minutes and both adjacent invalid values. To reproduce the earlier failure, restore
the same photo, pin and sequence with a different grant instant. The prior viewer displayed that
replacement time. replayWithSamePinAndSequenceCannotRewriteTaken now expects no panel.
The synthetic writer tests exercise refusal, reentry, unknown write outcome, failed feedback and
restore before and after sharing. They use an in-memory save callback. P30.15 at
9c8124617c877fca3cf57ff3628cbf8a97819c92 projects transient feedback without a story
instant. A covered grant can skip that feedback. Actual writer delivery, save codec and atomic
storage remain open.
The pinned Compose footer still needs to bind these rows in place of its single info string.
The ring tests use synthetic normalized coordinates. Mounted gesture routing remains open.
Keep real host compilation, shutter check, P32.01, P26.10, P19.05,
binding and lexicon delivery, viewer wiring, submission and Android SHOT open. Preserve the Book 1
GO, P25.25, owner GO and approved immutable P26.01 holds.

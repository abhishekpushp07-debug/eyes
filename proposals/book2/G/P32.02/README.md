# P32.02 · Photograph times

Run `bash check.sh LIB KERNEL DETAILS` on JDK 21 with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2
and Hamcrest 1.3. KERNEL contains the Studio kernel Kotlin files. DETAILS is the P26.10 directory.
Exclude fixture/ from all production and module test sources. It contains synthetic host and lexicon
signatures and adapter tests. The host APIs were inspected at
5318a2bce38e7d2a08aaed51390d89613e977155.

For the isolated Compose adapter run `bash android/check.sh LIB HOST KERNEL G`. G contains
the P26.10 and P32.01 drafts. Use the existing offline HOST described in P32.01, with Compose
Android 1.13.1, the Kotlin 2.5.0 Compose plugin, Robolectric 4.18.1 and its matching Android 17
plain and instrumented jars. The fixture compiles both modules together to exercise their
internal types. Only the test imports the surfaces loupe. Chat takes a modifier callback.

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

Construct ShutterGrants once on the session writer for each playback. Load Saved from the
same title, pack and slot as the world. The first valid root claims the current TitleSession
and playback. A duplicate or stale constructor has no records and cannot access persistence.
Weak keys allow session collection without freeing a live playback on viewer dismissal.
Only writer.reopen can transfer a pending claim. A new playback may restore the same slot.

Persist the complete Saved image and its cursor with the corresponding world in one transaction.
Cursor.through is the highest grant, share or restored sequence covered by the image. Two
pages may share a sequence. Cursor.transaction is a fresh storage UUID for every attempt,
including an equal retry. It stays outside the story, UI and world hash. An initial fixture
may infer its cursor from the records. A storage adapter must preserve the actual cursor.

On initial load the saved cursor must cover at least the session's restoredThrough sequence.
A valid set of links through 7 can still be stale if the world restored through 8. Previously
that image claimed playback and accepted grant 9. The JVM fixture now refuses the grant,
feedback, storage and access to those links. A corrected image through 8 can still claim
the same playback. Reopen the same page and invoke the retained Taken action before and
after the new one. Only the new choice can confirm. This checks the row callback on the JVM.
Android accessibility and validation of the boot transaction ID against storage remain open.

Return true after commit or false after definite refusal. On failure with unknown outcome
throw and let that call unwind. Only the storage actor may supply settled, returning the
transaction ID and its final outcome, or null while uncertain. Store refusal against the
attempted ID even though the previous cursor and records remain authoritative. Neither a
cache read nor a viewer acknowledgement resolves an attempt.

Reopen requires a fresh read after settlement. Cursor and all records must match the attempted
image on commit or the confirmed image on refusal, including devices regardless of row order.
A missing or stale result, failed read, changed frame or split image blocks writes and permits
another recovery attempt. The previous writer retires permanently on a successful handoff.

Run secondRootCannotStealThePlaybackDuringAnUnknownWriteOrAfterHandoff to contend from
another thread while the grant is saving, then try during recovery and after transfer.
In decodedActorResultRequiresTheMatchingWorldCursorAndCompletePageSlot a synthetic actor
atomically replaces one file with its result, cursor and known records, losing both replies.
A refused share and identical committed retry have different IDs. Even complete records with
a changed sequence or the earlier ID must leave the writer blocked. The decoded result and
matching slot restore one page after exactly two requests.

Run matchingSavedRecordsCannotSettleALostReceiptWithoutStorageAuthority in the JVM suite.
Lose the second share receipt after replacement and offer the exact prior and new snapshots
without settlement. Both must fail. In aDelayedReceiptSettlesOnlyItsOwnWriteEvenWhenARetryHasIdenticalRecords,
refuse the first transaction, then commit an identical retry and lose both replies. Deliver the
first receipt again, then the second receipt with an obsolete image. Neither can authorize a
writer. The matching second receipt and full slot recover one link after exactly two writes.
The synthetic file tests only this protocol. The production actor must verify the title,
pack and slot on initial boot, bind the real world cursor and save codec atomically to this
image and prove durable settlement across session replacement and process death.

To reproduce recoveryCannotForgetAConfirmedGrantOrSubstituteAnotherShare, accept a grant and
share one page. Throw on the second share, both before and after replacing the slot. During
recovery supply an empty save, the grant alone and copies with changed device fields. The old
writer handed out a replacement on the empty save. Each such read must now fail. Reload a
fresh copy of the actual slot, reject replay of the grant and first share and retry the second
share only if absent. The final slot has both links after three or four save calls.

Reserve the writer before resolving the grant. A queued viewer dismissal can arrive during
lookup, even before storage is called. It cannot start a second write. A failed lookup is safe
to retry because storage has not started. Once persistence starts, an unknown outcome still
requires reopening from storage. Only committed links are visible during either step.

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
Dismiss the footer before releasing its viewer. A queued row action then returns without reading
the old visibility predicate. Never retain line actions across openings.

For delayed confirmation call prepare on the panel with the live DetailsAnswer
attempt on the UI thread. Invoke the returned callback once with the current attempt for this exact
revealed occurrence, or null if stale. A later selection supersedes the previous one. The host still
owns writer validation and submission. Keep whole-panel actions separate. Neither route should
disclose an offer's expected field.

When a question accepts both picture and time picks, mount one PhotoDisplay on its own resolved
panel. Pass the same DetailsAnswer.Attempt as for the whole panel. Give active a side-effect-free
lookup of that exact displayed occurrence's live attempt, or null while unavailable. Route both
normalized P32.01 tap and lift coordinates to display.ring(x, y). Mount display.info(lexicon,
visible) for each opening of Info and dismiss that footer on close. A closed or replaced footer
retires its own time action. The image still accepts rings with Info hidden or no capture data.

Use show to preview the selection and bind the supplied callback to a separate confirmation
control. Discard a null result. Only the latest selection can confirm, including equal repeat
picks. Invalid points and informational lines leave the existing selection alone. A whole-panel
dispatch retires the display even after a known refusal. Dismiss the display on departure,
question replacement or retry and remount on a fresh panel. Cancel gestures on transform changes.
Keep ordinary image gestures independent of question availability. Hit testing and submission
remain with the host. Viewer acknowledgement never releases a writer with a grant or share in flight.

In a viewer column use display.PhotoControls for the picture and Info rows. Have gesture return
the current transform's stable attach function. Supply the lexicon and viewer text style. Apply
the provided modifier to the picture in place of the tap detector. Replace attach when the bitmap or transform
changes, even for the same page. This cancels the active gesture and retires delayed callbacks.
Give infoVisible a stable predicate unique to each opening, or null while closed. Once retired it
must stay false even if Info reopens before the next frame. Hiding Info leaves the gesture intact.
On page or question replacement create a fresh display and panel, even for an equal occurrence.
Disposal closes only the previous display. Keep ShutterGrants on the session writer.

If Info closes while the row is resolving the current page, ignore the row. A pending picture
selection remains confirmable unless another pick superseded it. The JVM fixture dismisses Info
during this lookup and checks both orders. It also drops the save receipt after dismissal during
capture. The writer rejects reentry until the save returns and requires a reload on lost receipt.

To reproduce a lost share receipt, keep the immediate Taken action and a pending picture
confirmation. In the share save callback, dismiss the footer, detach the viewer and deliver the
queued action. Previously it queried the detached viewer and interrupted the save. The JVM
fixture now reaches the simulated disk write, drops its receipt and checks that the old writer
cannot retry. Reopening from storage recovers one link. Only a fresh action can confirm Taken.

A queued lift must call display.ringIfCurrent with a lazy check of its transform. Dismiss the
display before detaching the viewer. Dismissal or a replaced attempt skips the transform
lookup entirely. A dismissal during that lookup also stops the pick before page access.
The JVM fixture dismisses a viewer during a share, reopens the prior committed page and picks
Taken again before the save returns. Neither the old input nor an obsolete transform can
replace the new pick. A definite refusal permits a fresh share only after the return.

A transform check may synchronously deliver a newer pick on the same display. To reproduce,
select Taken again inside the lookup and return true. Previously the older lift replaced the
second Taken with a ring. The display now counts previews across that lookup, so the newer pick
wins even when it was already confirmed. A fresh lift still works.

Keep currentTransform safe to call on both sides of the page lookup. For example, select
Taken at 2× zoom, lift and switch to fit while resolving the page. The old point must leave
Taken confirmable. If a fresh lift lands during the second transform check, its ring wins.
Closing the display during lookup skips that second check. The save callback still owns
the writer until it returns, even when a fresh display of the same page is already usable.

For a lost share receipt, switch to a new attempt and reselect Taken on a fresh display of
the same saved page before the old viewer is disposed. The queued lift must skip its old transform.
Acknowledge the old viewer, attempt a nested share, save the link, then throw instead of returning
the receipt. Only the fresh selection confirms. The old writer still hides the pending link and
refuses another write. A reload recovers both links and rejects replay of the second share.

To reproduce the stale lift, select Taken and hold the zoomed picture. Change to fit, lift,
then deliver the old transform's queued normalized point. Forwarding the point directly to
display.ring would replace Taken. changingTransformCancelsTheCrossAndRetiresQueuedLiftsOnly
requires Taken to remain confirmable and the next tap to use the new transform.

To reproduce the detached control failure, keep the mounted Taken accessibility action, close
Info, render a frame and invoke the retained action. The default clickable action tried to play
a sound through a detached Compose node before the row guard ran. The explicit Info action now
checks its own opening first and returns false on retirement. Touch still uses the normal clickable.

To exercise a lost receipt after file replacement, acknowledge the old viewer during a share.
Atomically replace the fixture slot, reopen the first page and advance the session frame while
resolving its grant. The retired frame must never read the detached viewer. Check the frame
both before and after asking for the current page. Drop the receipt, reject further writes on
that writer and recover both pages from the verified slot before retry. The temporary file uses
only the two known fixture records. It does not exercise the production save codec.

JVM evidence covers synthetic host doubles, grants and two panel content fixtures. The clock test
checks all 1,440 minutes and both adjacent invalid values. To reproduce the earlier failure, restore
the same photo, pin and sequence with a different grant instant. The prior viewer displayed that
replacement time. replayWithSamePinAndSequenceCannotRewriteTaken now expects no panel.
The synthetic writer tests exercise refusal, reentry, unknown write outcome, failed feedback and
restore before and after sharing. Most use an in-memory save callback. P30.15 at
9c8124617c877fca3cf57ff3628cbf8a97819c92 projects transient feedback without a story
instant. A covered grant can skip that feedback. Actual writer delivery, save codec and atomic
storage remain open.
The isolated Compose tests drive a synthetic picture with touchscreen events and merged Info
actions. They cover transform and page replacement and dismissal during a share. The production
viewer still needs to replace its single Info string and connect its own gesture and writer hosts.
Keep real host compilation, shutter check, P32.01, P26.10, P19.05,
binding and lexicon delivery, viewer wiring, submission and Android SHOT open. Preserve the Book 1
GO, P25.25, owner GO and approved immutable P26.01 holds.

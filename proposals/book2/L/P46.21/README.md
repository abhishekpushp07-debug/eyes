# P46.21 · Privacy settings

Run `bash P46.21/check.sh` from the L pockets directory on JDK 21 with JARS pointing to the
existing Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3 jars.

Use one settings writer. Bind the app consent store to the same queue's clear operation.
Record a minor answer at collection with answerMinor. The view also reconciles a previously
recorded minor answer before allowing any action on a switch. Read age from app settings.
Supply the last finished episode's batch ID, or null if unsampled. Never substitute an older
episode. The policy callback is for local navigation. Discard views on change or exit.

The preview reads the pending body itself. The only formatting change is line breaks.
It requires the compact synthetic P46.09 field order and P46.04 event encoding. A sent,
expired or withdrawn body has no preview. No second copy is persisted. The collector remains
responsible for event sequence validation. Deletion can remain pending offline.

Isolated JVM presentation contract only. P41.04 binding, approved copy, policy destination,
production encoding and persistence, Android semantics and both screenshot checks are open.
The test port captures bytes in memory. No live service, acceptance or release evidence.

Hold both grant objects, then delete without any sent IDs. The action completes immediately.
Both switches retain their values, but the old objects must fail identity checks even after
that instant completion. With a sent ID and no connection, the same retirement must already
hold while the deletion is pending. The tests exercise both paths. Producers must check
the exact captured grant before admission and stay paused while deletion is pending.
Bind ForgetRequest to the same app consent store. It now retires held work for every caller.

To reproduce the preview race, request the example while the last-episode lookup
withdraws and renews usage for the same batch ID. Only a fresh request may display
the replacement. In the interrupted deletion case, fail the queue replacement once
and decline diagnostics offline during lookup. The returned switches must already
reflect that choice, the example must be hidden, and the reconnect must delete
only the reserved ID. Neither case needs a second queue or a saved preview.

To exercise a failed opt-out, leave only the withdrawal journal writable. The current
view loses its preview immediately. Reopening must fail while the queue is unwritable.
Once storage recovers, reopen before admitting any work. Only diagnostics remains on.
A fresh usage grant must not bring back the example. This uses in-memory replacements,
not a device restart. Keep the host paused on exceptions and retain the journal.

If the age reader records a minor answer while returning a stale adult value, the
stored restriction wins immediately. Neither switch nor the example may appear.

Reserve one usage and one diagnostic report. During the example lookup turn
diagnostics off and request deletion offline. Lose the first confirmation.
Reopen using only the saved choices, pending flag and queue bytes. Usage stays
enabled, diagnostics stays disabled and the example stays hidden. The second
attempt must contain exactly the same two IDs and clear the pending flag on success.

For the interrupted completion case, time out the usage post, confirm deletion,
then fail only the final pending-flag clear. At the retry deadline and on reopen
the panel must show deletion pending with no example. Retrying the local clear
must allow fresh admissions without another upload or deletion. This exercises
the sender and settings together with a synthetic clock and in-memory storage.

Keep the clear failing on the first restart and turn diagnostics off there. Reopen
again and complete deletion. Usage stays enabled, the held grant expires and the
old example stays hidden even with a new batch waiting. In a separate test, change
the usage terms as the queue reads the day. The same view must hide the example
and show usage off, with the diagnostic report and switch untouched.
Also expire the diagnostic terms and change usage terms during the resulting
queue purge. Both switches must turn off before any preview can appear.

During preview, change usage terms on the first queue read and diagnostic terms
while clearing usage. Both switches must be off in the returned view. Separately,
change the recorded age during diagnostic cleanup with preview closed. The same
view must hide both switches, explain the restriction and clear both queues.
Keep settings actions serialized. Queue callbacks never write consent recursively.

Expire both grants together and let usage finish clearing. Fail the next
settings and queue replacements while the withdrawal journal still works.
The panel must fail to reopen until the queue is writable. Restore the old
wording version before recovery. The journal must still retire diagnostics.
Enable each switch afresh and check that neither old payload returns.

Record an underage answer with both queues populated. Fail only the final
withdrawal journal clear after both queues are empty. Keep it failing across
one reopen with a stale adult answer. Once the journal is writable, neither
switch can be enabled, the restriction is visible and no preview returns.

Decline diagnostics and fail the journal clear twice, including a restart.
The usage batch must survive byte for byte. Recover, then change usage terms
during the final age lookup. That view must omit the preview, disable both
switches and retain the explicit diagnostic refusal. Recheck age after a
lost grant because purging a queue can also change the recorded answer.

During the final age lookup, complete a deletion, change either switch or send the
displayed batch. The current switches survive a grant renewal, but a preview requires
the original usage grant and the same pending bytes after that lookup. Only a requested
example incurs this second queue read. If purges keep alternating between purposes,
stop after two age rechecks and ask for a fresh view. Use a single settings writer.

Start deletion offline with a reserved usage ID. Record a minor answer while
reading diagnostic terms after the final adult lookup. The same view must
hide both switches and the preview, explain the restriction and keep the
pending notice. Reconnecting deletes the reserved ID without resuming sharing.

# P26.09 · App info

Keep P26.05 beside P26.09 and run `bash check.sh LIB BASE CORE` with JDK 21 and Git.
LIB contains Kotlin 2.5.0 compiler, runtime, kotlin-test and kotlin-test-junit, JUnit 4.13.2 and
Hamcrest Core 1.3. BASE is the repository at `5318a2bce38e7d2a08aaed51390d89613e977155`.
CORE is kotlinx-serialization-core-jvm 1.10.0. Compile model, engine and phone separately for JVM 17.

The check uses P26.05 ReadingTargets with the pinned Target, Interaction and AppDef. It verifies
the three sliced source blobs before compiling AppDef without catalog validation and the engine
Input declarations and Journal logic without their wire serializers. Fixtures supply collection
operations, playback state and pin fields only. Exclude fixture/ from production builds.

To reproduce, open a built-in app with no icon while a different app is a search target. Confirm
the permissions row, then confirm the page. AppInfoPageTest expects one Input.Submit with the
active interaction and Details of the displayed app. AppJournalTest exercises session append
with unchanged and changed worlds. An accepted panel stays a reference. A typed answer still
becomes a choice when the attempt identifies a new option. This checks only an app identifier
and a bare typed target. The pinned hasText() does not inspect the new reading forms. Review
nested text separately before accepting any other forms in the journal.

The selector consumes only the visible playback prefix, in strictly increasing occurrence order.
Pass the current visible app or null, its authored storage line and an active tool question or null.
An answer references the exact displayed request. Rebuild at each rewind. Permission timestamps use
the first allowed decision after installation, even across midnight. Any visible icon is a possible
answer when the question accepts app details. No row indicates the winning option.

Keep one AppInfoHost on the UI thread per slot. Call longPress for a visible icon. Open the returned
menu action, mount the placement and dismiss the menu or placement on departure. Supply the identical
frame while the icon or page remains current. Replace it on every visibility, playback, facts or
question change. Use a single Attempt per question entry shared across slots. A genuine retry gets
a fresh Attempt. Recheck frame, offer and target at the writer. Return false only on definite refusal.

Share one AppInfoHost.Journal across all slots and owner replacements on a board. The writer calls
begin with its fresh removal ticket before starting the edit. Record only a terminal receipt, then
acknowledge the same ticket after its state has been applied. Require a fresh opening after settlement.
Missing acknowledgement keeps the page read-only. Conflicting receipts for the tracked ticket, lost() or a
throw during dispatch hold all new submissions. A new journal requires authoritative reconciliation.
This mirror trusts the writer and retains only the latest ticket. It cannot establish durability,
identify a false first receipt or discover unreported loss.

Wire serialization, durable journal replay, real episode playback, title storage, question and
writer integration, Android input, rendering and AppInfoShots with three and zero grants remain
open. Preserve P26.05, P14.06, P14.16, P21.06, P25.25, owner GO and approved P26.01 book2-start.

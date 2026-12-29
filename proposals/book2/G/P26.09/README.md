# P26.09 · App info

Keep P26.05 beside P26.09 and run `bash check.sh LIB BASE CORE` with JDK 21 and Git.
LIB contains Kotlin 2.5.0 compiler, runtime, kotlin-test and kotlin-test-junit, JUnit 4.13.2 and
Hamcrest Core 1.3. BASE is the repository at `5318a2bce38e7d2a08aaed51390d89613e977155`.
CORE is kotlinx-serialization-core-jvm 1.10.0. Compile model, engine and phone separately for JVM 17.

The check uses P26.05 ReadingTargets with the pinned Target, Interaction and AppDef. It verifies
eight source blobs, compiles Emit directly and redirects Item's collection imports to the local
stand-in. It isolates AppDef from catalog validation and Input and Journal from wire serializers.
The check also compiles DirectorState with standard collections, the pinned SessionState decision
gate, TitleSession.hasApp and TitleSession.playFrom against a recording actor. Fixtures supply
collections, playback state, pin fields and unused payload types. Exclude fixture/ and host/
from production builds.

In the standalone host test, open a built-in app with no icon while a different app is a search target. Confirm
the permissions row, then confirm the page. AppInfoPageTest expects one Input.Submit with the
active interaction and Details of the displayed app. AppJournalTest exercises session append
with unchanged and changed worlds. An accepted panel stays a reference. A typed answer still
becomes a choice when the attempt identifies a new option. This checks only an app identifier
and a bare typed target. The pinned hasText() does not inspect the new reading forms. Review
nested text separately before accepting any other forms in the journal.

Call revealedAppFacts with AppReveal disclosures for a single pinned episode in strictly increasing
reveal order. Include each visible ItemAdded, Opened and Closed. Associate a close with the accepted
Input.Choose and pre-input story clock from its own step. Each verified AppNotice binding maps a main
operation index to the exact SysEvent and app id. The binding must also identify the installer or
the dialog index, allow option and displayed permission names. The grammar has generic app.notice
and perm.request fields. Do not guess an installer or parse a button label. The caller must verify
these associations and supply a complete binding table.

The tests use synthetic disclosures. Only a revealed request, one matching opening and a chosen
close with the matching accepted input can grant permissions. Reinstall clears old grants.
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
begin with a fresh removal ticket. Start the child edit only inside its dispatch block. Give the
terminal callback to the child writer and keep it alive across disposal. Invoke it on the UI thread
only with a definite outcome. Only the child writer acknowledges its exact ticket after applying
the receipt. Parent acknowledgment is independent. Early acknowledgment has no effect.
Require a fresh opening and press after settlement.
Missing acknowledgement keeps the page read-only. Conflicting receipts for the tracked ticket, lost() or a
throw during dispatch hold all new submissions. A new journal requires authoritative reconciliation.
This mirror trusts the writer and retains only the latest ticket. It cannot establish durability,
identify a false first receipt or discover unreported loss.

## Session connection

Create SessionAppInfo with a stable visible icon lookup, a shared journal, a UI executor and the
local miss action. Keep the executor alive across slot disposal. At long press, supply the exact
published SessionState, storage, AppDisclosure and verified notice bindings. Open and mount
the returned menu as above. Call dismiss on departure and remount on any disclosure change.
AppDisclosure.through is the last disclosed event index. Opens and closes may share an item
sequence. The trusted director adapter must bind this cursor and its ordered input to the exact
session publication. Never substitute director.revealed for the occurrence cursor. Each pill is
checked against the visible context. The public item sequence alone cannot prove a choice was
accepted or disclosed.

The engine uses the pinned decisionContext and untried app-detail options. Unnamed visible
panels take the local miss action. Named selections go through TitleSession.playFrom with
the exact displayed publication. A pending edit prevents answer lookup and display. The shared
reservation survives page disposal and remains held until the session result reaches the UI.
A refused submission requires a fresh press. Unknown delivery stays blocked. A mailbox result
establishes no disk durability.

The production disclosure producer, actor and VM run, verified title bindings, wire serialization, durable replay,
real episode playback, title storage, Android input, rendering and AppInfoShots with three and zero grants remain
open. Preserve P26.05, P14.06, P14.16, P21.06, P25.25, owner GO and approved P26.01 book2-start.

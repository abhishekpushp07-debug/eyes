# Person page

Create `PersonPage.Visible` from the current revealed season view. Supply the single cast player, visible peers keyed by cast ID with their original identity and service classification, visible messenger threads keyed by thread ID and the app IDs that own them. A null peer identifies a group with current visible members. Pass the host's display labels for each row. Never use a preload, group alias or future title as a private heading.

Pass only currently revealed P29.15 stamps to `named`, keyed by cast ID. For each stamp with a non-null revealed name, use `Named(stamp.identity, name)`. A name requires the exact original mask and contact kind and must match the decoded display name. Missing or mismatched entries keep the cast's private label. The page does not read the engine or parse patterns.

The menu uses `owner`. All app entry points use `page` for the same cast ID. Supply individual revealed calls with their season-unique IDs in log order and a calls app ID only when installed. Each call preserves its own log row. Media requires an opened preview and the sender's visible thread. Its source retains episode and sequence. Ambiguous call IDs and repeated opened media keys within a thread are omitted. The call route is a local proposal only. LOG_ROW remains held.

`Visible` snapshots its inputs, including group membership. Build a new view after a reveal, rewind or profile change. Resolve the current page by `contact` even if two people have the same heading.

Keep one `PersonPage.Host(::receiver, host.nav::open)` per phone host. On the UI thread install each new visit or reveal snapshot,
including a missing page. Use `host.show(visible.page(id, format), accepts = accepts)` for a read-only page.
For an open direct conversation use `host.show(visible.conversation(thread, format), policy, accepts)`.
Render `visit.page.heading` in the header and bind `visit.strip` to the oldest history item when present.
Only an unsaved UNKNOWN sender with a number and no revealed name gets a strip. The policy defaults to disabled.
Replacing a visit detaches its strip before installing the next one. Always replace on naming, even if the name
looks like the old mask or the contact stays unsaved. A rewind gets fresh controls.

Bind each row to that visit's `open(row)` and call `visit.close()` when the screen loses ownership.
Supply a read-only `receiver()` that returns null unless the host is attached, playing and has
a non-null foreground shell page visit. Return `Receiver(visit, depth, app, current, media, resolve)`
from that same snapshot. Pass the stack size including Home, the current app and route, all media
rows addressable by the receiving threads, and the actual plugin route lookup. Missing apps resolve
to null. Include collisions and unopened rows in this lookup. Never filter by the tapped episode first.

The visit captures the shell token on binding. After the page-specific `accepts` callback returns true,
the host reads the receiver again and requires the same token by identity. It rejects plugin fallback
and an exact repeat of the two-entry stack `Home, App(route.app, route.destination)`. Opening the
same target from a longer stack still changes the stack. A successful tap retires the visit before
dispatch. A veto leaves the strip and other rows available. Rebind after any app round trip.

`ChatRoute.Media` carries only thread and sequence. The receiver must find exactly one matching row,
already opened, with the same episode and the page's contact as sender. Sequence zero and negative
seed rows are valid. Install a fresh page when a new episode reuses a sequence, even if the label
does not change. Nonpositive episodes are omitted before the host check.
Calls stay visible as separate proposals and cannot open while LOG_ROW is held.

While `accepts` runs, a second tap on that visit is ignored. A veto or exception releases the guard for retry
only if the visit is still current. A new visit owns its own guard and strip immediately, even if the old
callback returns true and both headings and row labels match. The old callback cannot reopen the prior visit.

The navigation callback may show the same page again before the first tap returns.
PersonNamingTest first taps a held call, then opens the other messenger and reopens the page
inside the callback. Only the replacement visit can route back, even after the old visit closes again.

To reproduce the old stale tap, retain a callback for the first thread, reopen the same page instance and invoke the old callback. Previously the old page accepted its own row. `reopeningTheSamePageRevokesBothTheOldTapAndItsDisposal` now checks that only the new visit opens the second thread, exactly once.

From the checkout root use JDK 21 and LIB and SERIAL as in P29.04. Run `bash proposals/book2/F/P29.16/check.sh`.
The synthetic JVM check compiles P29.03 sender classification, P29.04 identity, P29.14 policy and strip,
P29.15 Naming.kt, ID serializers, frozen collections and ChatRoutes.kt with the Compose annotation removed.
It extracts Contact, TypingProfile, ContactKind and SysEvent from the model sources. To reproduce stale callbacks,
open Block or Add, reveal a name and invoke the old confirmation, close or tap. PersonNamingTest checks both dialogs,
cross-messenger headings, rewind and navigation disposal. The pattern is synthetic. Production decoding, wire
serialization, Mini data, live cast, log and navigator adapters, Compose rendering and Android SHOT remain open.
PersonPageShotsTest checks only the two heading arguments.

The same command runs PersonNavigationTest with the checkout's ShellNavigator, PhoneReducer,
PhoneUiState, ShellRestore and the routing portions of AttachedNavigator, ShellController and
ChatPlugin. It substitutes JVM collections, property delegates and a synthetic attachment flag,
omits Android tracing and director synchronization, and exercises no Compose mount. The JVM supplies shell state, the plugin lookup and synthetic receiving rows.
The receiver logic runs inside PersonPage. Live data wiring remains open.

To reproduce the lost tap, reopen the current thread on a two-entry stack, then tap the second
messenger. The first tap must leave the strip enabled, the shell token unchanged and the save count
unchanged. Repeat on Home, list, thread. Opening the same thread now reduces the stack to two
entries, changes the token and detaches the strip. For media, offer two episodes with the same
thread, sequence zero and label. Missing, ambiguous, unopened, wrong-sender and wrong-episode
matches must leave the visit usable. With only the new episode addressable, only its own row
can open and save the destination once.

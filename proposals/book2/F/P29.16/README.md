# Person page

Create `PersonPage.Visible` from the current revealed season view. Supply the single cast player, visible peers keyed by cast ID with their original identity and service classification, visible messenger threads keyed by thread ID and the app IDs that own them. A null peer identifies a group with current visible members. Pass the host's display labels for each row. Never use a preload, group alias or future title as a private heading.

Pass only currently revealed P29.15 stamps to `named`, keyed by cast ID. For each stamp with a non-null revealed name, use `Named(stamp.identity, name)`. A name requires the exact original mask and contact kind and must match the decoded display name. Missing or mismatched entries keep the cast's private label. The page does not read the engine or parse patterns.

The menu uses `owner`. All app entry points use `page` for the same cast ID. Supply individual revealed calls with their season-unique IDs in log order and a calls app ID only when installed. Each call preserves its own log row. Media requires an opened preview and the sender's visible thread. Its source retains episode and sequence. Ambiguous call IDs and repeated opened media keys within a thread are omitted. The call route is a local proposal only. LOG_ROW remains held.

`Visible` snapshots its inputs, including group membership. Build a new view after a reveal, rewind or profile change. Resolve the current page by `contact` even if two people have the same heading.

Keep one `PersonPage.Host(host.nav::open)` per phone host. On the UI thread install each new visit or reveal snapshot,
including a missing page. Use `host.show(visible.page(id, format), accepts = accepts)` for a read-only page.
For an open direct conversation use `host.show(visible.conversation(thread, format), policy, accepts)`.
Render `visit.page.heading` in the header and bind `visit.strip` to the oldest history item when present.
Only an unsaved UNKNOWN sender with a number and no revealed name gets a strip. The policy defaults to disabled.
Replacing a visit detaches its strip before installing the next one. Always replace on naming, even if the name
looks like the old mask or the contact stays unsaved. A rewind gets fresh controls.

Bind each row to that visit's `open(row)` and call `visit.close()` when the screen loses ownership.
The host must confirm foreground access and the currently revealed app and route in `accepts`.
Capture the non-null shell page visit at bind time. At tap time require the same visit by identity
and an attached, playing host. Reject a missing destination or a plugin that resolves
`route.destination` to another screen. Reject an exact repeat of the two-entry stack
`Home, App(route.app, route.destination)`. The shell issues no new visit for that transition,
so retiring the page would disable the strip and the next tap. A longer stack can still change
when opening the same app and route. After leaving and returning, even identical routes require
a fresh binding. Keep these checks in the shell adapter, which owns the stack and playback state.
For media it must verify the exact episode and sequence in the target thread. Reject ambiguous destinations
because `ChatRoute.Media` carries only thread and sequence. Media with a nonpositive episode is omitted
before the host check. A valid episode may have sequence zero or negative seed rows. When a new episode
reuses a thread and sequence, install a fresh visit even if the label is unchanged. Each successful tap
retires the visit before dispatch.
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
omits Android tracing and director synchronization, and exercises no Compose mount. The synthetic
host authorizes just one media row, in episode one at sequence zero. Live resolution remains open.
To reproduce the lost tap, omit the two-entry stack guard in that test. Open the current conversation again,
then try the second messenger. The strip was detached before the shell could create a new visit.
With the guard, the second messenger opens after unlock. A stale callback after an app round trip
cannot open media, and the fresh callback commits the exact app, thread and sequence zero.

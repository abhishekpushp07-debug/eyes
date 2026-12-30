# P45.14 · Purchases in settings

Isolated JVM draft. From the L pockets directory with JARS set to the existing Kotlin 2.5.0 jars,
run in Bash on JDK 21.

```sh
bash P45.14/check.sh
```

Create a section for each settings visit. Bind its file and P45.12 service to one store
session. Supply title and product names in display order. Use the same verified snapshots
for the P45.09 row and the section. Grants open episodes without becoming purchases.
On success report the verified purchase count even when a title or product name is missing.
Show only named rows. Never substitute an identifier or proof for a missing name.

On one writer bind `session::current` from P45.12 to both the service and the section.
The default guard is for a fixed session with explicit retirement. Capture
`val controls = section.controls` when rendering. Use that handle in callbacks, including
queued taps. Call `controls.restore(purchases, progress::ownership)` once per tap to publish a current,
verified result to P45.09. Omit the callback when no row is bound. Do not also dispatch
`pressRestore()` or feed that same reply back via `ownership()`. Independent ownership updates supersede
an outstanding request. Failed queries leave rows intact. Capture the originating section
in every callback and publish ownership in order. Never forward a superseded restore
result to P45.09. Keep verification and disk work off the UI path.

Use `updateNames(names)` for a display-only change within the current visit. Publish verified
ownership via `ownership(snapshot)` or replace both together via `replaceCatalogue(names, snapshot)`.
Both snapshot calls supersede any outstanding restore even with identical purchased IDs.
Redraw and capture fresh controls after each update and when a running restore ends,
including failure or cancellation. Old controls
cannot query or launch the store. Direct section methods are for immediate calls only.
Looking up fresh controls inside a queued callback loses its origin.

To reproduce a lost reply, suspend Restore while one pass is visible. Rename that pass
and add a name for another. Passing the previous snapshot to `replaceCatalogue` discarded
both a verified reply and an unavailable-store error in separate runs. With `updateNames`,
the running request still blocks duplicate taps. A verified two-pass reply publishes once
and uses the new names. An unavailable store leaves the renamed row and a retry message.

To reproduce an unintended retry, suspend a restore, replace the catalogue and start
another restore. Change the pass labels twice while the new query runs. Queue a tap
on the last redraw, let the store fail and then dispatch the queued tap. It used to
query again without a fresh press. The failed result now invalidates that handle.
The test also returns an old success after the failure and an old failure before
the new success. Neither old reply changes ownership or releases a newer request.

The cancellation test renames a pass while Restore waits, cancels the request and
replays the queued taps. Only fresh controls can retry or open history. The retry
retires the visit inside its publication callback. Even controls captured in that
callback must then ignore taps.

To reproduce a lost restore line, restore two passes before their names arrive, then
replace the catalogue with one name and the same verified purchases. The line must still
report both passes and flag the missing name. Restore results survive name changes, including
when no purchases were found. Rebuild the message using the current names. Clear the result
when the purchased IDs change, a new restore starts or the visit ends. Two different passes
can have the same count and no visible names. An already cancelled caller leaves the line intact.

Bind the order history and refunds tap to `controls.openOrderHistoryAndRefunds`.
The host supplies a synchronous launcher for the store's fixed page. It takes no account,
product or receipt data and returns false on launch failure. Display `historyError` by the
link, separately from the restore result. The JVM test uses fake launchers only.
A second history tap during that launcher is ignored for this visit, even after a redraw.
A replacement visit can open its own history before the first launcher returns. The old
result cannot set an error on either the retired view or the replacement. If the launcher
throws, the exception propagates and a later tap can retry.

Call `section.retire()` on its writer before leaving settings or switching accounts.
Retirement clears rows, messages and actions. Late results and new requests are ignored
permanently, even if the same account returns. Cancel the visit scope and subscriptions.
On account change retire the service session and discard its storage binding as well.
Retiring a section cannot cancel a service write or protect callbacks redirected by a host
to another section.

To reproduce stale settings, restore one named pass, fail the history launch and replace
the session while the visit is idle. Read the old visit before another reply arrives.
The previous pass, restore line, history error and actions could still appear. The test
reads each field first in a separate visit. Each read now checks the session on the writer.
The host must still trigger a redraw on replacement and discard any copied screen state.

The JVM offer fixture uses the same service and a separate feedback instance per
sheet opening. It exercises Restore with Buy disabled, retires the dismissed opening
before reopening the same product, and checks verified delivery after a retry.
The settings fixture replaces a session during a query. The late Rejected result
retires the old section without showing an error or touching the replacement.
An active session's Rejected result still shows a failure.

This isolated compile uses the draft `:ui:hub` imports from `:services:core`. The P26.04
scaffold covers the app only. The hub's module edges and coroutine classpath remain unproven.
No dependency or module graph change is proposed here.

Synthetic verified snapshots only. `PurchasesSectionShots` supplies the empty and one-pass
source states. The JVM run checks both inputs. Android rendering, goldens and both SHOT
checks remain open. P45.09, P45.12, coordinator, verification, real account and settings
binding (P41.04), lexicon, store history and refunds destination and lifecycle dispatch
remain unverified.

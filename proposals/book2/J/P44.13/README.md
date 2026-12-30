# P44.13 · Account settings controls

One serialized host owns this standalone presentation draft. Each visit concerns
one selected title and one active client. Present the unavailable state without
actions, the signed-out state with a user-initiated sign-in button, or the current
profile's display name and progress setting. Keep display names out of logs.

Construct `AccountSection { currentBinding }` with a pure, synchronous read of
the live provider binding on the UI writer. Return null when unavailable.
Keep one stable reference per mount. Allocate a fresh reference on every
replacement, including a return to the same client. Read it even from the old
host. Bind actions to the same provider used to obtain the displayed state.
Before repaint, a replaced provider can no longer authorize a press, edit or
confirmation. A change during disposal prevents dispatch. A change after
dispatch discards the reply but cannot undo an operation already in progress.

Share the same CloudConsent, RestoreOffer and TwoSaves instances across the
account section and its title page. Use the constructor or the three exposed
owners. Every new presentation, departure, edit, sign-in or confirmed deletion
retires the previous controls and all three sheets before starting another
action. A cancelled deletion keeps the view. Disposal can itself open a new
visit. Check isCurrent(view) before rendering a returned view. Reentrant
replacement stops the old action and invalidates its refresh result.

In the app, retire the view with `leave()` before identity, client, selection or
navigation changes. Retire it before starting an asynchronous refresh too. Discard
any returned observation if the visit, profile session, title, client or setting
changed during lookup. Check again before calling `signedIn`. Bind the switch to
the original `editConsent(title)` action. Only offer deletion when there is a save.
Bind the delete callback to P44.09's one-shot `deletion()` result for that
visit. That action owns one P44.04 conditional offer from the selected
client. A raw client deletion could delete a later replacement.

Two taps on Delete share one pending confirmation. Cancelling preserves the view.
An edit, a sign-in press or a confirmed deletion consumes the view before invoking
its callback. False from the confirmation indicates cancellation, a retired
action, a failed deletion or a reply that arrived after leaving the visit.
The same visit check applies to a sign-in reply. A retired reply can no
longer request a refresh, even if the operation succeeded. This cannot undo
a completed deletion. Refresh only on a current result or a fresh visit.
Ignore older asynchronous results if another visit now owns the screen. Never
retry a confirmation on a new offer. The app still owns cancellation of pending
operations on departure. Turning uploads off does not itself delete anything.

## Reproduction

From here, use the existing JDK and jars identified in P44.04 and the same four
kernel sources at 5318a2bce38e7d2a08aaed51390d89613e977155.

```bash
JARS=/absolute/path/to/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh
```

Keep P44.10, P44.11 and P44.12 alongside this draft. Twenty-one methods cover
provider replacement before repaint, a return to the same client, unavailable
service, disposal and a suspended reply. P44.02 and P44.04 fakes exercise a same-summary overwrite
during confirmation, cold replacement, a suspended upload and sign-in retirement.
The pending upload and confirmed deletion compete for the same revision.
Whichever commits first retires the other. Switching off then on also retires
the old upload and confirmation, even during deletion preparation. These
checks use a trivial admission callback to isolate the guarded operation.
A second visit during a successful deletion and departure during sign-in
both retire the earlier reply. After a quota refusal, require a new press.
A competing deletion and replacement still invalidate that offer, even
with uploads off. P44.09 tests the durable floor and later sync separately.
The local slot is represented by an untouched byte array. The hub main source
has no service dependency. Keep cross-module scenarios in an app harness before
integration. During verification, departure, sign-out, unavailability or a confirmed
deletion retires the save choice even when verification later succeeds.
The tests also cover a replacement inside restore disposal, an edit during
profile replacement and a suspended delete across sign-out and return.
Actual settings, local writes, app navigation,
P41.04, set-aside dates and restoration, accessibility, lexicon, UI and SHOT
remain open. No live or device operation was performed.

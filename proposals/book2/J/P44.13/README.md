# P44.13 · Account settings controls

One serialized host owns this standalone presentation draft. Each visit concerns
one selected title and one active client. Present the unavailable state without
actions, the signed-out state with a user-initiated sign-in button, or the current
profile's display name and progress setting. Keep display names out of logs.

In the app, retire the view with `leave()` before identity, client, selection or
navigation changes. Retire it before starting an asynchronous refresh too. Discard
any returned observation if the visit, profile session, title, client or setting
changed during lookup. Check again before calling `signedIn`. Bind the switch to
the original `editConsent(title)` action. Only offer deletion when there is a save.
Bind it to `delete()` on the exact original `CloudOffer`. A raw client deletion
would target the latest slot and could delete someone else's replacement.

Two taps on Delete share one pending confirmation. Cancelling preserves the view.
An edit, a sign-in press or a confirmed deletion consumes the view before invoking
its callback. False from the confirmation indicates cancellation, a retired
action or failed deletion. Refresh the active visit after a completed action.
Ignore older asynchronous results if another visit now owns the screen. Never
retry a confirmation on a new offer. The app still owns cancellation of pending
operations on departure. Turning uploads off does not itself delete anything.

## Reproduction

From here, use the existing JDK and jars identified in P44.04 and the same four
kernel sources at 5318a2bce38e7d2a08aaed51390d89613e977155.

```bash
JARS=/absolute/path/to/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh
```

Seven methods exercise P44.02 and P44.04 fakes, including a same-summary overwrite
during confirmation, cold replacement, a suspended upload and sign-in retirement.
The pending upload and confirmed deletion compete for the same revision.
Whichever commits first retires the other. Switching off then on also retires
the old upload and confirmation. These checks end at the conditional operation.
The app must still coordinate deletion with any later sync and durable receipts.
The local slot is represented by an untouched byte array. The hub main source
has no service dependency. Keep cross-module scenarios in an app harness before
integration. Actual settings, local writes, P44.10 and P44.12 integration,
P41.04, set-aside dates and restoration, accessibility, lexicon, UI and SHOT
remain open. No live or device operation was performed.

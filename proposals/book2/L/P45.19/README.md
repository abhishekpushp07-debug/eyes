# P45.19 · One Buy press

From the directory containing the L pockets, set J to the absolute path of J32 proposals/book2/J
and JARS to the existing Kotlin 2.5.0 compiler, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest jars.

```bash
bash P45.19/check.sh
```

Use one OutboundPay per service writer. Bind the enabled title-page offer to its product and
a handler that checks the current offer by identity before calling BuyProgress.pressBuy.
Call the returned function only on a physical or accessibility Buy action. Rebinding retires
the previous handler. The shared P44.21 gate must call consumeBuyPress for Purchase only,
refuse false, and synchronously run the admitted block once. Launch billing inside that block
with the bound store product ID alone. Never defer a launch or return a cold flow to replay.
If a press was accepted by BuyProgress but the gate refused, the host must deliver Failed
or Cancelled for that attempt to recover the row. Retry needs a fresh offer. Cloud permission
and sign-in cannot authorize Buy.

The tests join the draft hub and core in one module, with the P44.21 interface in fixtures
and a counting test double. They simulate six episode access checks, other allowed sends,
store queries, cancellation, stale presses, refusals and delayed or repeated callbacks.
Only the test runs the fake store flow synchronously. The host supplies trusted offer and press
callbacks. No observation of UI input or real billing calls is claimed.

The script compares J32 P44.01 row names plus Purchase against L P45.01 and this draft enum. Preserve J's two
consent rows and append L's Purchase row when integrating. Details query the store by product
IDs. Ownership queries have no app payload and use the store account. Neither authorizes Buy.

Keep P44.21, P45.06, P45.03 and all integration gates open. Replace the two-kind enum once,
drop the interface fixture and move the hub exercise to a host test at integration. The real
adapter call and parameter scans, checkOutbound, accepted documents, refusal UI and production
wiring remain unverified. All holds remain.

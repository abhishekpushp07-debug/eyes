# P45.19 · One Buy press

From the directory containing the L pockets, use JDK 21. Set J to the absolute path of J49 proposals/book2/J
and JARS to the existing Kotlin 2.5.0 compiler, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest jars.

```bash
bash P45.19/check.sh
```

Use one OutboundPay per service writer. Capture the enabled title-page offer when rendering Buy.
Pass its product, the exact P45.12 `session::current` and `{ line.pressBuy(sheet, offer) }`.
Invoke the suspending handler only on a physical or accessibility Buy action. Retire the
session on departure. Returning to the same account needs a fresh session and a fresh press.
Never check an account name or read the latest session from a mutable host variable.

Binding checks the session before and after reading the product. A retired render leaves the
current handler in place. If a newer handler binds during lookup, it wins even in the same
session. Supply only the current enabled offer. A delayed handler cannot submit a replacement
offer with the same price and product.

In begin, call P45.10 coordinator.begin(id) once. Return null on rejection. Otherwise return
a synchronous launch function that captures the exact attempt for coordinator.update.
Waiting for the writer grants no permission. The shared P44.21 gate must call consumeBuyPress
for Purchase only, refuse false, and immediately run the admitted block once. The binding and
session must still be current at admission and launch. Hand only the bound product ID to
billing. Never defer a launch or return a cold flow to replay. Cloud permission and sign-in
cannot authorize Buy.

If the host accepted a press and no launch occurred, report Failed for that exact offer only
while its session remains current. Retry requires a fresh offer. Never synthesize a cancellation
from a failed ownership query.

Thirteen tests compile the draft hub, core and app together with the P44.21 interface fixture and
a counting gate. A suspended ownership query holds the writer while a press waits in begin.
Both session replacement and rebinding suppress the old send. Only the fresh press can launch.
The tests also cover retirement before a press and during consent, six episode access checks,
other sends, store queries, cancellation, refusal and delayed or repeated callbacks. Only this
fixture collects the fake flow synchronously. No observation of UI input or real billing is claimed.

To reproduce the stale binding, bind a fresh handler, then deliver an older session's render
before the fresh press or during consent. Also replace the session or bind a new offer while
the old render reads its product. All four cases preserve the fresh handler and allow exactly
one product ID through. The fifth case replaces the session after admission. The gate has
already counted that admission, but the old launch callback never runs. The next genuine press
has its own admission. Neither the counter nor the synthetic launch spy proves a billing call.

The script compares J49 P44.01 row names plus Purchase against L P45.01 and this draft enum. Preserve J's two
consent rows and append L's Purchase row when integrating. Details query the store by product
IDs. Ownership queries have no app payload and use the store account. Neither authorizes Buy.

Keep P44.21, P45.06, P45.03 and all integration gates open. Replace the two-kind enum once,
drop the interface fixture and move the hub exercise to a host test at integration. The real
adapter call and parameter scans, checkOutbound, accepted documents, refusal UI and production
wiring remain unverified. All holds remain.

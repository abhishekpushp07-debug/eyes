# P47.08 · Start-up, re-budgeted

Isolated JVM proposal for the cold service sequence. Call boot once with a serialized main
dispatcher and a worker dispatcher. Read settings off main, even in release. Await the actual
first hub frame. Only then launch the six deferred actions in order. Each launch must be
nonblocking and leave results, retries and consent to its coordinator. An uncaught launch
failure stops the remaining sequence. This plan cannot be restarted. The exit reader must
use complete P46.13 coverage as in P47.06. The host reports debug main-thread reads, writes
and network use synchronously and restores the previous policy on close.

Check cancellation between calls, including the nonblocking launches. A cancellation during
sync must prevent the exit-history and profile starts. An exit-history read already dispatched
still belongs to its P47.06 owner. These checks cannot undo work a service has started.
On the main dispatcher the first caught monitor fault remains fatal. Cancellation or an
escaping host failure still takes precedence. The monitor closes once even on failure.

From the staging root with JDK 17+, Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and the
existing supporting jars, run `bash K/P47.08/run.sh lib build-startup` with a fresh output.
The eight cases include cancellation at each boundary, a caught monitor fault for each
access kind, a host failure after interception and a second boot attempt after cancellation.
In a scratch copy move `host.queryPurchases()` just after `host.probeTier()` on the worker.
The ordering test must reject that copy.

The JVM fixture supplies dispatchers, an access monitor and the frame signal. Android
StrictMode, P13.03 graph and composition, actual service hooks, P47.07 profiles and
P45.24 device timing are open. Keep P25.25, Book 1 GO, immutable approved P26.01 and
P42.25 GO on hold. No integration or acceptance claim.

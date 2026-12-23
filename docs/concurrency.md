# One writer per session

The host constructs `AppDispatchers(main, default, io)` at the composition root
in `:app` or `:platform` and passes it in. Other production code never reads
`Dispatchers.*` directly.

Only the session actor (P09.23) changes story state. It processes messages
one at a time in a single coroutine on `default`. The coroutine owns the state
even if its thread changes. Sending a message is the only way to request a change.

File reads and writes run on `io`. Send immutable inputs to that work and return
its results to the actor. UI collectors on `main` receive immutable snapshots
and send user actions back as messages.

Use no locks or shared mutable state. Suspend while waiting. `runBlocking`
belongs only in tests. In `runTest`, pass `TestDispatchers(testScheduler).dispatchers`
to the session so that all three contexts follow the same virtual clock.

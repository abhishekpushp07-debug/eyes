# Compose review

1. Keep public and internal parameters stable. Copy mutable inputs to immutable values before exposing them.
2. Hoist state to the screen owner and remember event lambdas at the call site.
3. Read fast-changing values during layout or drawing. Use lambda versions of `offset` or `graphicsLayer` so scrolling does not restart composition.
4. Keep allocations out of draw blocks. Prepare reusable shapes, brushes and paths ahead of time.
5. Use `derivedStateOf` for values that depend on scroll state but change less frequently.
6. Give every lazy row a stable key and a content type.

Run `./gradlew composeReportCheck` to compile the debug variants and inspect their compiler reports. The task runs in the gate. Record an exception in `config/compose-allow.txt` only with the affected symbol and the specific reason it cannot skip.

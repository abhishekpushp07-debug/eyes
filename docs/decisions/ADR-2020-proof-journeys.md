# ADR-2020 · Use the real inventory in conversation tests

The quote, picker and proof controls belong to separate apps. Their production
dependency graph stays separate. The chat unit tests use the evidence app's
public picker and card through a test-only project dependency. This lets
journeys exercise one selection path with the same held-pin checks and delayed
commit as the player interface. No app depends on another at runtime.

Remove the test dependency if these joined checks move into the application
module. Keep the independent inventory comparison and the checks against the
compiled episode and engine replay.

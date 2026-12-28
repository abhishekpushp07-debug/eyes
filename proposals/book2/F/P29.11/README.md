# Story deadlines

From the repository root, run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.11/check.sh` with JDK 21, the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3. This compiles kernel story time and the VM's Choose and Timeout declarations extracted without serialization annotations. InteractionId aliases the VM's Int. The tests use a synthetic clock, profile and in-memory store.

## Owning a wait

Use a single serial director owner. Seed its store with `DeadlineSave(occurrence, 0, bound)` on a new visit. Never reuse an occurrence, even for the same interaction. On entry or restore call `DeadlineTimer.restore(occurrence, store)`. This claims a fresh revision before publishing and refuses a missing or different wait. Discard old listeners and actions. Supply all current blockers together at each lifecycle update. On resume capture the new run for callbacks and gestures. Use one monotonic time source per process.

The store must compare the full expected save and atomically replace it together with any supplied story clock and VM input. Reject stale writes. A null input checkpoints only the wait. After a refused write retry through lifecycle with current blockers. After an ambiguous write read back the authoritative store and restore from it. Checkpoint failure can lose unsaved elapsed time across process death.

`letTimePass(nowMs, capturedRun)` and natural expiry both stop ticks, save zero and attempt the same Timeout. A refused timeout stays due until a clear lifecycle sample. If a blocker arrives exactly at expiry, zero is saved and dispatch waits for clearance. A completed wait is cleared. A matching `choose(nowMs, capturedRun, option)` before expiry submits Choose without changing the clock. Option zero is ordinary. At the boundary expiry wins. Only the VM can validate and resolve an option or interpret timeout routing. The unsaved constructor supports timeout-only callers.

## Evidence and limits

The selected JVM tests exercise the profile, pauses, restore, deliberate pass, duplicate ownership, failed checkpoints, lost replies and the choice boundary. The store is an in-memory test implementation. Production persistence, the real VM transaction and routing, profile loading, Android lifecycle and UI actions remain open.

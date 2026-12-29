# Story deadlines

From the repository root, run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.11/check.sh` with JDK 21, the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3. This compiles kernel story time and the VM's Choose and Timeout declarations extracted without serialization annotations. InteractionId aliases the VM's Int. The tests use a synthetic clock, profile and in-memory store.

## Owning a wait

Use a single serial director owner. Seed its store with `DeadlineSave(occurrence, 0, bound)` on a new visit. Never reuse an occurrence, even for the same interaction. On entry or restore call `DeadlineTimer.restore(occurrence, store)`. This claims a fresh revision before publishing and refuses a missing or different wait. Discard old listeners and actions. Supply all current blockers together at each lifecycle update. On resume capture the new run for callbacks and gestures. Use one monotonic time source per process.

The store must compare the full expected save and atomically replace it together with any supplied story clock and VM input. Reject stale writes. A null input checkpoints only the wait. After a refused write retry through lifecycle with current blockers. After an ambiguous write read back the authoritative store and restore from it. Checkpoint failure can lose unsaved elapsed time across process death.

`letTimePass(nowMs, capturedRun)` and natural expiry both stop ticks, save zero and attempt the same Timeout. A refused timeout stays due until a clear lifecycle sample. If a blocker arrives exactly at expiry, zero is saved and dispatch waits for clearance. A completed wait is cleared. A matching `choose(nowMs, capturedRun, option)` before expiry submits Choose without changing the clock. Option zero is ordinary. At the boundary expiry wins. Only the VM can validate and resolve an option or interpret timeout routing. The unsaved constructor supports timeout-only callers.

## Evidence and limits

The selected JVM tests exercise the profile, pauses, restore, deliberate pass, duplicate ownership, failed checkpoints, lost replies and the choice boundary. The store is an in-memory test implementation. Production persistence, the real VM transaction and routing, profile loading, Android lifecycle and UI actions remain open.

## Visible story clock draft

With the same jars, Kotlin Test and its JUnit adapter, also set SERIAL to the absolute path to kotlinx-serialization-core-jvm-1.10.0.jar. Run `LIB="$LIB" SERIAL="$SERIAL" bash proposals/book2/F/P29.11/clock-check.sh` at the repository root. This exercises both suites. The original timer-only check still works without the additional engine files.

Call `RevealedWorld.openDeadline` for a validated blocking question at full reveal. A seconds-only fuse also works on an untimed world. A story close needs a visible live minute. The later of that minute and the VM clock accounts for a prior timeout with no intervening timed item. A past close is rejected. Equality starts due, even with a seconds override. Restore an existing occurrence from the store instead of starting another wait.

For a non-null input, the store first checks the occurrence, revision, authoritative world and reveal cursor. Pass the expected wait, proposed minute and input to `beforeDeadlineInput` on that view. Reject a null result. Use the returned world as the VM step's input. Only an accepted step may publish the resulting world, journal entry and cleared wait in one transaction. Never publish the candidate separately. A story timeout advances the candidate clock. A real-time fuse or ordinary choice leaves it intact. No option is inferred from Timeout.

The check retains the pinned story clock scan, prefix search, dated bubble handling, cast constructors and selected VM declarations. The fixture reduces world and item types, substitutes read-only collections for persistent ones and omits validation and wire handling. It checks a prepared VM input world using synthetic steps. Full VM routing, journal replay, persistence, visibility in the phone clock and lifecycle integration remain open.

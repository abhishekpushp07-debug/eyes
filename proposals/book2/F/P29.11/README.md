# Story deadlines

From the repository root, run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.11/check.sh` with JDK 21, the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3. This compiles kernel story time and the VM's Choose and Timeout declarations extracted without serialization annotations. InteractionId aliases the VM's Int. The tests use a synthetic clock, profile and in-memory store.

## Owning a wait

Use a single serial director owner. Seed its store with `DeadlineSave(occurrence, 0, bound)` on a new visit. Never reuse an occurrence, even for the same interaction. On entry or restore call `DeadlineTimer.restore(occurrence, store)`. This claims a fresh revision before publishing and refuses a missing or different wait. Discard old listeners and actions. Supply all current blockers together at each lifecycle update. On resume capture the new run for callbacks and gestures. Use one monotonic time source per process.

The store must compare the full expected save and atomically replace it together with any supplied story clock and VM input. Reject stale writes. A null input checkpoints only the wait. After a refused write retry through lifecycle with current blockers. After an ambiguous write read back the authoritative store and restore from it. Checkpoint failure can lose unsaved elapsed time across process death.

`letTimePass(nowMs, capturedRun)` and natural expiry both stop ticks, save zero and attempt the same Timeout. A refused timeout stays due until a clear lifecycle sample. If a blocker arrives exactly at expiry, zero is saved and dispatch waits for clearance. A completed wait is cleared. A matching `choose(nowMs, capturedRun, option)` before expiry submits Choose without changing the clock. Option zero is ordinary. At the boundary expiry wins. Only the VM can validate and resolve an option or interpret timeout routing. The unsaved constructor supports timeout-only callers.

## Evidence and limits

The selected JVM tests exercise the profile, pauses, restore, deliberate pass, duplicate ownership, failed checkpoints, lost replies and the choice boundary. The store is an in-memory test implementation. Production persistence, full VM integration, profile loading, Android lifecycle and UI actions remain open.

## Visible story clock draft

With the same jars, Kotlin Test and its JUnit adapter, also set SERIAL to the absolute path to kotlinx-serialization-core-jvm-1.10.0.jar. Run `LIB="$LIB" SERIAL="$SERIAL" bash proposals/book2/F/P29.11/clock-check.sh` at the repository root. This exercises all four suites. The original timer-only check still works without the additional engine files.

Call `RevealedWorld.openDeadline` for a validated blocking question at full reveal. A seconds-only fuse also works on an untimed world. A story close needs a visible live minute. The later of that minute and the VM clock accounts for a prior timeout with no intervening timed item. A past close is rejected. Equality starts due, even with a seconds override. Restore an existing occurrence from the store instead of starting another wait.

For a non-null input, the store first checks the occurrence, revision, authoritative world and reveal cursor. Pass the expected wait, proposed minute and input to `beforeDeadlineInput` on that view. Reject a null result. Use the returned world as the VM step's input. Only an accepted step may publish the resulting world, journal entry and cleared wait in one transaction. Never publish the candidate separately. A story timeout advances the candidate clock. A real-time fuse or ordinary choice leaves it intact. No option is inferred from Timeout.

The check retains the pinned story clock scan, prefix search, dated bubble handling, cast constructors and selected VM declarations. The fixture reduces world and item types, substitutes read-only collections for persistent ones and omits validation and wire handling. The original clock tests check a prepared VM input world.

## Replay at a saved deadline

Inside the single writer's transaction, call `applyDeadline` with the authoritative pre-input save, pack, journal, proposed minute and input. Commit the returned step and journal with the cleared wait only on success. A rejected VM input, ignored action or fault returns null. The journal keeps the submitted Timeout even if the VM resolves it to option zero. A manual choice of zero remains Choose.

To restore one transition, obtain the trusted pre-input checkpoint including its occurrence, revision, remaining wait, world, reveal cursor, journal prefix and position. Verify the same episode, compiled bindings and pack. Call `replayDeadline` on that view with the recorded journal and the independently known occurrence and position. It checks the prefix and reads exactly the next input. A Timeout uses the checkpoint's closing minute. A seconds-only fuse leaves the clock untouched. Use the returned prefix for subsequent replay. Never append to the recorded journal during restore.

The caller must authenticate and pair those checkpoint fields. An input alone cannot recover a lost story deadline or identify a repeated visit. This proposal adds no save format or durable checkpoint. The pinned VM still expects a positive integer deadline in the compiled direction. Binding a story close to that representation remains open.

Run the same `clock-check.sh` command above. The standalone fixture uses the pinned VM apply and recorded-input paths, selected acceptance arms, open and timeout logic and journal append. The check directory supplies a synthetic pack, numeric fields, execution effects, choice validation, result tracking and drive boundary. It omits JSON parsing and substitutes identity for the journal reference conversion used by other inputs. Keep those files out of production sources. Replay from episode start, the full VM, persistence, phone clock display and lifecycle integration remain open.

## Pair a restored wait with the replayed episode

On the single session writer capture a `DeadlineCheckpoint` containing the very same `CurrentEpisode` submitted for saving and the wait revision for this visit. Supply that trusted pair and the authoritative store to `Restored.restoreDeadline(checkpoint, store)` only after the session's normal successful rebuild. Treat null as a refusal. Never restart a full budget on a failed claim. Rebuild the pair from authoritative data before retrying.

The check compares the loaded episode including its journal, carry, seed and director snapshot. It verifies the world and pack key, both nonblank pack hashes, the restored reveal boundary, blocking choice and cursor. The VM's `choiceDirection` uses the first matching Ask instruction position. A direction keyed by the interaction index can point at a different question. Require the same positive integer deadline accepted by the VM. Keep the already scaled total and remainder. The store must atomically claim the exact saved revision and reject a different occurrence even with matching interaction and remaining time.

Use the same `clock-check.sh` invocation above for four suites. It now also extracts the pinned choice lookup and selected save, replay, cursor, snapshot and header declarations. The fixture supplies an in-memory store, a minimal carry, synthetic ops and numeric JSON fields. It bypasses the actual loader, wire codec and compiler. No new save field, side file or persistence format is defined. The host still needs to store the pair atomically. A missing or changed pack hash, including legacy blank structural hashes, requires separate recovery. Mapping story-time bindings into a compiled pack remains open.

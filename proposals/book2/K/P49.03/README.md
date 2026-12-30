# P49.03 · Watch

Isolated Kotlin/JVM draft for `:script:cli`. Use one serialized owner. `WatchDraft.run` blocks on
a null timeout and restarts its quiet window after every save. Supply a monotonic clock, a
complete ordered result from the incremental compiler and a live independent grant. Enroll
before any producer reads. Call `saved()` for edits during a callback, including identical saves.
If a save arrives inside `await`, a queued `QUIET` belongs to the previous save. The watcher
discards that timeout and waits for a full quiet interval after the new save.
Loss of the grant cancels a queued save, even during the authority read at expiry.
Restoring the same inputs under a newer grant requires a fresh save. If that save arrives
during the same read, it gets its own quiet interval.
When the owner reports withdrawal, then a save, then the return of the grant, the save
belongs to the withdrawn interval. The watcher ignores it even if recovery sees a new
grant and voids the old prepare before the return notification arrives.
A save delivered after the return can start a new quiet interval.
If the read then returns an older epoch or a stale absence, that answer cannot cancel
the fresh save or authorize anything. The next timeout reads the grant independently.
A conflicting answer for the newly delivered epoch still retires it.
The watcher checks again after reading the start clock, before reading the compiler's result,
and after formatting it. A save or withdrawal during the first clock read skips that compile.
While copying a deferred result it rechecks the grant after each map, iterator, entry and
list read. A withdrawal inside a getter stops the copy before any subsequent getter runs.
If a save or withdrawal arrives while printing diagnostics, the remaining lines are suppressed. A failed compile retains the preceding in-memory generation.

When a build depends on mutable inputs, pass its own validation function as
`Built.matchesPlan`. It must compare that exact captured plan with the current sources
and selectors and return false if the comparison is unavailable. Only a frozen result
may omit it. Watch checks the grant first and the plan last before accepting a build,
preparing handover and confirming a pending attempt. Deliver every save and authority
transition during that check synchronously. A changed plan discards the selection even
if the grant still matches. Restoring the inputs cannot revive the old attempt. The last
good generation stays readable and any pending occurrence still needs its exact void.

For each compile, pair each compiler input with the same captured text and writer path using
`WatchDraft.CapturedSource`. Resolve the originating input before calling `diagnostic`, since
different directories may share a basename. A missing column points to the first nonblank
character or column one. Explicit columns use one-based UTF-16 indices and cannot split a
surrogate pair. The header keeps the editor column. The caret preserves tabs and skips
nonspacing and enclosing marks. Other characters retain one space per UTF-16 unit, so wide
glyphs and joined emoji may still depend on terminal rendering. A null result
means the reference is inconsistent. Report the failure without borrowing a different excerpt
or treating the compile as successful. The caller supplies the advice.

The authority must advance its epoch for every withdrawal and return, independently of pack
contents and local events. Forward each transition in order to `grantChanged`, including
a null observation during idle time before the first prepare. Use the observed value from the
event. Reading only the latest value can miss a withdrawal followed by an identical return.
The event alone never authorizes a prepare. Missing or conflicting evidence retires the observed epoch. A later
save needs a newer grant. A simulated undispatched prepare stays pending across edits until a
current newer grant explicitly voids that exact occurrence. Identities last for this process only.
No file observation, disk publication, real compiler connection, service, restart or dispatch.

The tests use the sibling P49.02 disk cache with synthetic lowering. After a season check,
withdrawing the grant and restoring the inventory with identical bytes and timestamp leaves
the plan valid. Neither a successful result nor a diagnostic from that occurrence can be read
by the watcher. A new save can reuse the cache, run its own season check and deliver once.
The diagnostic retains the captured writer path, line, column and excerpt.
A same-size register change under an unchanged grant leaves the synthetic pack bytes
identical. The original plan still fails before prepare and during a pending attempt.
Other tests change the plan at compile completion and interrupt its check with a
save or grant withdrawal.
One case replaces the inventory with a same-size file at the same timestamp during
withdrawal. There is no compile on return. A fresh save rebuilds once and the pack
and exported flags agree with a second build in a clean directory.
Five tests save inside a deferred diagnostic read, then replace the inventory as the
timeout expires. A repair rebuilds one pack. Restoring the earlier bytes hits the cache
and reports the original diagnostics. In both cases the intermediate edit stays unread,
the old prepare stays pending, and compilation waits another 100 ms on the test clock.
Three of these delete the inventory during withdrawal. The new grant and save arrive before
the interrupted authority read returns. An old grant or absence preserves the newer save.
An equal-epoch answer naming a different prepare discards the repair without lowering.
The old prepare remains pending until the next grant names it exactly. An explicit save
under that grant waits 100 ms and rebuilds once. A separate control checks that a
contradiction within the new epoch blocks both the queued save and a retry.
Three further cases save while reading a deferred success. At expiry the grant disappears
and the same inventory returns with its original timestamp. Withdrawal during the wait
or the authority read suppresses the stale compile. A new save, including one delivered
inside that read, starts at 300 ms, reuses the cache and checks the season again.

Run `bash K/P49.03/run.sh` or `bash proposals/book2/K/P49.03/run.sh` from a root with the existing
Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in `lib/` and JDK 17+. Scratch stays in `build/k3/`.
The runner compiles P49.02 and its test fixture first, then the CLI and its tests as a
separate Kotlin module. No cross-module friend access is required.
P49.02, P04.11, P25.25, Book 1 GO, approved immutable P26.01 and P42.25 GO remain open.

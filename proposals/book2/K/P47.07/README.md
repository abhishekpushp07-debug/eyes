# P47.07 · Baseline profiles, second edition

Isolated journey plan. Run `bash K/P47.07/run.sh lib fresh-output` from the checkpoint with
JDK 17+, Bash and the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. This compiles the Kotlin plan
and three JVM tests. The runner then supplies the compiled plan and Kotlin runtime to
`tools/device/profiles.sh --dry-run` via PROFILE_PLAN_CLASSPATH, checks the emitted counts in
`fresh-output/plan.txt` and verifies that other invocations fail. No Android process starts.

## Journey coverage

The startup profile covers only the hub through its first frame. Include that path in the
baseline too. Preserve the P25.06 boot, cold open, receive, reply, send, day, chat scroll,
picker, typed search and compare milestones. Exercise both directions in a long conversation.
Use P47.08 service ordering. Never force deferred work into startup to get more rules.

The six proposed first-open summaries cover recorder, call, scene, stream, paper and case
board. Retain every other journey as well, including settings, a language change and six
instrument routes from P32.21. Reconcile that list with the full host inventory before use.
The two arms each plan ten cold starts and 24 separate first opens on a physical Floor phone.
Keep all samples and the original cold median per arm. Do not average across journeys or modes.

## Host requirements still open

- Keep the pinned P25.06 generator, UI assertions, profile collection and rollback behavior.
  Require fresh app-owned startup and baseline rules after the last hub change. Verify rule
  counts and actual packaging. Never substitute a sample file. The profile files are absent here.
- Rebuild and reinstall, confirm actual compilation state in each arm and reset first-open
  conditions before each trial. Verify one device and matching build inputs except profile
  state. Use a new Enrollment object per verified comparison. Bind it upstream to both arms.
  The local validator checks identity, unique trials, positive durations and declared compilation.
  It cannot prove identity, hardware, ordering, measured UI milestones, freshness or compilation.
- Supply each raw reading with its own provenance to a separate run log. P47.22 keeps
  profileColdMs and profileFirstOpenMs unscored. Its summary has one slot per key on a phone.
  Preserve mode, journey and repetition before any conversion from nanoseconds to milliseconds.

P47.01 and P25.06 remain dependencies. Android generator compilation, real collection, profile
freshness, committed nonempty rules and Floor timings remain open. Preserve P25.25, owner GO,
approved immutable P26.01, P26.25, independent P35/P42 reviews, P42.25 GO, chapter holds,
CAST-01, LOG_ROW, level 0, 2D fallback and P50 owner GO. No integration, ledger, BUILD or DEV claim.

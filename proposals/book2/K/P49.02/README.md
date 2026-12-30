# P49.02 · Compiling only what changed

Isolated Kotlin/JVM draft for `:script:compiler`. Pass `CompileCache(output, compilerVersion).build`
the manifest, cast, ordered episode sources, a deterministic compiler and a summary-only season
check. The compiler must consume the supplied snapshots and return the pack and complete exports.
Change `compilerVersion` when lowering or pack options change. Use `buildWithWitness` for bound
producer evidence. Both modes return data without publishing it.

When lowering emits file references, set `EpisodeSource.sourceNames` to the script and binding
names relative to the writer's project. Read these same names from `CompileInputs`. Moving either
file invalidates its episode even with identical bytes. Omit names for path-independent outputs.
A missing required history file stops the entire build before lowering, including on a warm cache.

For separate question registers, supply `EpisodeSource.questionInventories` keyed by the
zero-based position of each choice in the episode AST. Look up the matched choice at that
same position in `CompileInputs.questionInventories`. Repeated prompts can have different
facts and binding tables can be reversed. The cache sorts by position and preserves each
file's complete bytes, including duplicate rows. Missing files stop capture. The producer
still owns scope, row validation and diagnostics. Omit the map for a single combined register.
Include effective delivery membership at each choice when it can affect the result.
A missing register file stops capture, while a present file with missing facts must reach
validation. Stop lowering on failure. Restoring an earlier revision may reuse its evidence.

Supply all possible reads, including names that do not exist yet. Omit the selector to observe
everything or use an empty summary to observe nothing. Lowering and plan rechecks both match
exact names even when a caller stores flags in a case-insensitive set. Matching preserves producer order and
separates flags, pins and threads. A changed export reaches an indirect reader only when an
intermediate episode changes the summary that reader uses. The season check runs even on all hits.

The draft captures ordered inputs and selectors before the first lowering callback, isolates
hashes, summaries and reused pack buffers, and retains the disposable per-episode disk cache.
Shared inventory and projection files with the same path are read and hashed once per capture.
Every save and plan recheck starts a new capture, even if timestamps match.
Enroll the complete revision before any producer reads, including override selection.
Retire the occurrence on withdrawal even if the bytes later match. A cache hit or a matching
plan proves no continuing authority. Keep inputs stable during capture. Supply any inventory, options,
history and overrides from that revision. The calling compiler owns pre-override selection and validation through
use. Publication, recovery and dispatch stay separate.

## Reproduce

From a directory containing `lib/` with the existing Kotlin 2.5.0 compiler, stdlib, JUnit 4.13.2
and supporting jars, run `bash K/P49.02/run.sh` with JDK 17 or newer. If the proposal is nested,
use `bash proposals/book2/K/P49.02/run.sh`. Scratch goes under `build/k3/`.

Twenty-three synthetic tests cover wording, direct and transitive reads, common files, deletion, corruption,
concurrent edits, shared and scoped inventories, shared buffers and input isolation.
A same-size binding edit that moves a target without changing the timestamp must refresh its
source location even when the pack bytes match. A later rejection must use the new location.
Deleting a rejected binding before rendering its diagnostic must preserve the captured excerpt.
The next capture must stop if the file is missing. Restoring good bytes during rejection keeps
the original diagnostic for the failed attempt and permits a later cache hit.
If the binding and inventory disappear during rejection after a wording edit in episode 1,
restoring only the inventory still blocks all lowering. Restoring both valid inputs reuses
the wording edit and the earlier good binding evidence. All six results match a clean build.
If the rejected binding is restored while the episode script disappears, no lowering can
start until the script returns. A same-size replacement at the original timestamp invalidates
the old plan and rebuilds only its own episode. The witnesses match a separate clean build.
The test-only WatchSeason fixture gives the CLI tests captured packs, references and summary
observations without exposing compiler internals.
A different valid target saved during rejection leaves the diagnostic identical to a clean
failure. On the next save the changed episode exports a flag. Only that episode and its two
flag readers rebuild. Even when the edited pack is byte-identical, the new target must appear
in its witness. The repaired build and a disk cache hit must match a separate clean build
for all six packs, witness generations, digests, evidence bytes and season summaries.
When the original binding returns during rejection, a same-size inventory edit with the
same timestamp can invalidate it again before the next capture. The old plan must fail.
The warm attempt, a clean attempt and a retry during a second save must all report the
original binding's missing target. Only the next capture may accept the newly listed target,
remove the flag and rebuild its two readers. An unchanged retry must reuse all six results.
Replacing the inventory during episode 1 lowering retires the plan on disk. The in-flight
build must still check the captured season and match the clean pre-edit result. The next
save must reject episode 2 at the same path, line, column and excerpt as a clean rejection,
even if the inventory disappears and the binding moves while reporting the error.
No lowering can start while the inventory is missing. Restoring it must rebuild only
episode 2 and its two flag readers, then agree with clean compilation and a warm retry.
A duplicate fact in a captured choice must still fail
when the file is repaired during earlier lowering. The next capture accepts the repair and
resolves both choices in reversed binding order. A failed rebind after a move preserves the earlier
evidence. Deleting the old binding then blocks that path before any lowering. Rebuilding from
the new names can produce identical pack bytes with new evidence. The six-episode
timing assertion measures synthetic recompile only. Real lowering, title byte equality and title
latency remain unverified.
P49.01, P04.01, P06.13, P25.25, Book 1 GO, immutable approved P26.01 and P42.25 GO remain open.

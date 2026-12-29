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

Supply all possible reads, including names that do not exist yet. Omit the selector to observe
everything or use an empty summary to observe nothing. Matching preserves producer order and
separates flags, pins and threads. A changed export reaches an indirect reader only when an
intermediate episode changes the summary that reader uses. The season check runs even on all hits.

The draft captures ordered inputs and selectors before the first lowering callback, isolates
hashes, summaries and reused pack buffers, and retains the disposable per-episode disk cache.
Shared inventory and projection files with the same path are read and hashed once per capture.
Every save and plan recheck starts a new capture, even if timestamps match.
A caller still needs a stable input revision during file capture. Supply any inventory, options,
history and overrides from that revision. The calling compiler owns pre-override selection and validation through
use. Publication, recovery and dispatch stay separate.

## Reproduce

From a directory containing `lib/` with the existing Kotlin 2.5.0 compiler, stdlib, JUnit 4.13.2
and supporting jars, run `bash K/P49.02/run.sh` with JDK 17 or newer. If the proposal is nested,
use `bash proposals/book2/K/P49.02/run.sh`. Scratch goes under `build/k3/`.

Thirteen synthetic tests cover wording, direct and transitive reads, common files, deletion, corruption,
concurrent edits, shared and scoped inventories, shared buffers and input isolation. The six-episode
timing assertion measures synthetic recompile only. Real lowering, title byte equality and title
latency remain unverified.
P49.01, P04.01, P06.13, P25.25, Book 1 GO, immutable approved P26.01 and P42.25 GO remain open.

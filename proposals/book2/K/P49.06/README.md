# P49.06 · Jump to a line

Run `bash K/P49.06/run.sh` from the extracted checkpoint or
`bash proposals/book2/K/P49.06/run.sh` from the checkout root. Keep sibling P49.02, P49.04 and P49.05
in place. Use JDK 17+ and existing Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in `lib/`.
Temporary classes stay in `build/k3/`.

Pass `play --at e2:21` as three arguments to a jump for the pinned title and episode.
For an explicitly targeted launcher VIEW only, pass `studio://title/demo?episode=2&line=21`
and the verified installed title ID to JumpLink with a callback to the same jump's at method.
The caller verifies component, package and action per P13.18. No exported scheme.
The link lives in an opt-in app/src/dev tree instead of shared main to avoid automatic
inclusion in release. Only debug and internal may opt in. The JVM check inspects draft
source placement. Android wiring and merged manifest, class and release APK scans remain open.

Bind the title, episode, pack, source map and campaign to one checked P49.04 Revision.
Keep one JumpSelection for all CLI and link callbacks for that title and episode.
Call retire before a change or loss, including before reads that could fail. Enroll
the checked generation, digest and ordered lines for a fresh revision. Pass it and
`owner::selected` to a new Jump. Have the owner recheck the active plan on each read.
An observed mismatch retires the old Jump permanently. A plan check alone can pass
after an A to B to A edit. The caller must report replacements even between reads.
Each Step must identify the revision and full past actually used. Never relabel
cached output. The adapter owns verification of generation, map, pack and carry provenance.
Use one serialized owner, immutable continuations, ordered moves, terminal-safe names and
deterministic callbacks. The campaign is copied with one opaque result per earlier day
and all flags, so matching flags alone cannot identify a past.

Reveals belong to incoming edges. Two different inputs can reach the same continuation.
For the active carry, keep the opening and one ordered batch and resulting state per
source state and input. This leaves the P49.05 search bound and deduplication unchanged.
Replay checks each batch, including order and duplicates, against these observations.
A discrepancy withholds both the rehearsal and any recommendation for that route.
Keep the final VM input while stopping director visibility just before the first matching
item. The default search uses campaign frequency. A selected past must match a complete
sample. On exhaustion, a second bounded search ranks distinct alternatives by changed
results plus changed flags, then first appearance. The suggestion uses a one-based index
in the complete sample list. A limited search gives no suggestion. Selection stays explicit.

Sixteen synthetic tests compile the cache, sim, CLI and app declarations in one JVM module.
One uses P49.02 with a test lowering that moves a line and restores the original inputs
without changing pack bytes. Only the current link dispatches across equal continuations.
The app parser takes a callback. Cross-module visibility for the route API, actual CLI,
mini replay, source maps and real VM/director snapshots remain open. The in-memory
rehearsal type and three local refusal probes exercise policy only. No production save,
sync, event or achievement adapter is connected. Keep any future rehearsal import separate
and serialized via the session actor per P10.14. The pinned SaveFile has no rehearsal field.
No format changes. Retain F0 generation and durability requirements, H3 recovery and dispatch
holds, P49.05, P13.18, P10.14 and original gates including P25.25,
Book 1 owner GO, approved immutable P26.01 and P42.25 GO. No formal acceptance.

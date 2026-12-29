# P49.06 · Jump to a line

Run `bash K/P49.06/run.sh` from the extracted checkpoint or
`bash proposals/book2/K/P49.06/run.sh` from the checkout root. Use JDK 17+ and existing
Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in `lib/`. Temporary classes stay in `build/k3/`.

Pass `play --at e2:21` as three arguments to a jump for the pinned title and episode.
For an explicitly targeted launcher VIEW only, pass `studio://title/demo?episode=2&line=21`
and the verified installed title ID to JumpLink with a callback to the same jump's at method.
The caller verifies component, package and action per P13.18. No exported scheme.
The link lives in an opt-in app/src/dev tree instead of shared main to avoid automatic
inclusion in release. Only debug and internal may opt in. The JVM check inspects draft
source placement. Android wiring and merged manifest, class and release APK scans remain open.

Supply immutable, ordered P49.05 campaign samples with one opaque result per earlier day,
stable flags, terminal-safe names and deterministic callbacks. Lines are ordered new reveals.
Keep the final VM input while stopping director visibility just before the first matching
item. The default search uses campaign frequency. A selected past must match a complete
sample. On exhaustion, a second bounded search ranks distinct alternatives by changed
results plus changed flags, then first appearance. The suggestion uses a one-based index
in the complete sample list. A limited search gives no suggestion. Selection stays explicit.

Nine synthetic tests compile internal sim, CLI and app declarations in one JVM module.
The app parser takes a callback. Cross-module visibility for the route API, actual CLI,
mini replay, source maps and real VM/director snapshots remain open. The in-memory
rehearsal type and three local refusal probes exercise policy only. No production save,
sync, event or achievement adapter is connected. Keep any future rehearsal import separate
and serialized via the session actor per P10.14. The pinned SaveFile has no rehearsal field.
No format changes. Retain P49.05, P13.18, P10.14 and original gates including P25.25,
Book 1 owner GO, approved immutable P26.01 and P42.25 GO. No formal acceptance.

# P47.02 · A tier below the floor

Isolated proposal based on H35 `notes/lite`. Retain the H rules, aliases and five
platform tests. The host now gets a typed base from `deviceTier` and can call
`base.settingName()` without a second read. Keep `deviceTierName` for older callers.
Choose any override in the debug host only. Pass the selected base to memory and
decode limits. Recompute effects from that same base on every saver notification.
Pass the effective Lite comparison into screen entry. Never infer the base from LOW.

| Production file | Switches checked | Cost decision |
| --- | ---: | --- |
| P47.02 DeviceTierProbe | 2 | Saver step and label |
| P47.04 TierBuckets | 1 | Pixel and cache limits |
| P47.05 MemoryBudget | 1 | Soft ceiling |
| P47.11 AudioBudget | 1 | Loaded cues |
| P47.12 GovernorV2 | 1 | Maximum effect level |

Run `bash K/P47.02/run.sh lib build-tier` with a fresh output path, JDK 17+,
existing Kotlin 2.5.0 compiler and JUnit 4.13.2 jars. In a checkout prepend
`proposals/book2/` to K. The runner supplies Android signatures, compiles the
platform and memory sources, then checks the typed API from a separate host
without friend access. It runs the sixteen fake descriptions and two host tests.

The harness uses the pinned compiler parser only outside the app. It scans sibling
K production Kotlin sources mentioning DeviceTier. New filenames, switch counts,
catch-all branches on subject switches and missing qualified enum cases require
review. It skips unrelated subjectless conditions in GovernorV2. This is a source
inventory. It cannot resolve inferred or indirect uses in other code. Before
integration compile every consumer, check persisted names and ordinals, and
resolve the render module's platform imports at the host boundary. Android sampling,
real debug and power events, physical timing and P47.01 remain open.

Preserve P25.25, Book 1 owner GO, immutable approved P26.01, P26.25, independent
P35/P42 reviews, P42.25 GO, P50 owner GO, CAST-01, LOG_ROW, 2D stills and level 0.
No integration or ledger evidence.

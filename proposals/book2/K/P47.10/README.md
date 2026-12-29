# P47.10 · Papers and loupes on a small phone

Run `bash proposals/book2/K/P47.10/run.sh lib build-pages` from a checkout or
`bash K/P47.10/run.sh lib build-pages` from the extracted checkpoint. Use a fresh
output path, JDK 17+ and the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

Five module tests use synthetic page handles, source coordinates and measured
heights. A sixth test in the runner registers a drawn-pages pool against P47.05
using a four-tier stand-in for P47.02. Only the external host depends on platform.

## Host contract

Use one serialized owner. Supply the P47.05 share as the byte ceiling, capped here
at the P31.16 default of 12,000,000 bytes. The proposed page counts for Lite,
Floor, Mid and Reference are 1, 3, 5 and 7. Keep one cache per document layout.
Aggregate simultaneous caches in a single pool. Retain the measured offsets for
the life of that layout. After detaching old displays, update the visible range
outside draw. Replay available recordings and use direct 2D rendering for misses,
including any visible pages beyond the count limit. Close after the last detach.

Pass a conservative cost before recording. Admission calls MemoryBudget.tryGrow
synchronously. A denial skips recording. Each returned handle owns a distinct
allocation with stable byte cost and nonthrowing measurement and release. A failed
recording cleans up partial work itself. An overrun is discarded but its transient
peak cannot be undone. The image owner counts shared tiles and their pins once.
Do not include their allocations in drawing costs.

Pass the inverse-mapped focus in source pixels and viewport dimensions in physical
pixels. Zoom here means display pixels per source pixel, at least one. The loupe
doubles it. Send the half-open crop to the shared region decoder. A null result
keeps the sized preview. The image owner must bind and clear displays with the
P36.17 pin lifecycle.

Real P31.16 recording, P32.01 loupe interaction, decoder wiring, platform host,
heap, screenshots and device measurements remain open. Preserve CAST-01, level 0,
2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01 and P42.25 GO.
No formal acceptance.

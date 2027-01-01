# P48.08 · Episode video weights and optional units

Isolated Kotlin/JVM proposal. Run from the K checkpoint root with existing Kotlin 2.5.0,
JUnit 4.13.2 and supporting jars in lib, a JDK targeting 17, and a fresh output directory.
Use proposals/book2/K instead of K in the checkout. Run git show in a local clone
containing the pinned work-j commit, or supply the matching file as argument three.

```sh
mkdir -p build/k2
j=proposals/book2/J/P43.08/services/core/src/main/kotlin/studio/services/core/delivery
git show "80a3e41b5cd627fdffd6b22f6280d6cf494edea3:$j/PrefetchPolicy.kt" > build/k2/PrefetchPolicy.kt
bash K/P48.08/run.sh lib build/k2/video build/k2/PrefetchPolicy.kt
```

The third argument is the unchanged J30 P43.08 policy. The runner verifies SHA-256
`27617042ed0c674054c94db457feee43c1571b5a0331c09eb78c337212e00fe6`.
The optional fourth argument points to K containing P48.07. The runner verifies both
synthetic header sources. Thirteen compiler tests use a temporary kernel AssetId.
Ten service tests exercise the J policy and K extension in the same package. When reconciling
the two PrefetchPolicy.kt files, append the extension to the existing policy and retain J’s code.

## Budget and cut the same accepted files

Use `planVideos(episodes, film, release, declarations, declaredFilm)` for the synthetic compiler rehearsal.
From the source manifest and resolved bindings supply one `EpisodeClips` per episode, including
empty ones. Preserve the exact season slug (`01` and `1` differ) and episode number. Include each
canonical clip ID once in every episode that uses it, before grouping files for delivery.
Supply the opening film asset ID separately, or null for a title without a film. Never infer
these declarations from charged rows or from the ordinary media totals in P36.16.
Missing, extra, duplicate or misplaced entries fail with `ASSET_VIDEO_INVENTORY` in both modes.
Episode numbers must remain unique in a plan because the current companion keys use only the number.

Supply each resolved asset with its P48.07 headers, sidecar and complete P48.06 accepted movie rows.
The planner checks each input in the selected mode, then uses the same rows for the 360
and 540 cuts and the independent 540 film total. A validation error returns its fixed code
with no report or units. A release excess retains the table and withholds all units.
Development retains the cuts and any missing-provenance warnings by asset ID.
A passing report with no episodes is valid.

Keep declarations, asset IDs and mapping to accepted rows trusted and stable throughout
the call. The planner cannot authenticate their origin, detect a joint omission from source and
charged rows, or prove that an ID resolves to the intended file. Manifest wiring remains open.
`cutVideoUnits` and `videoBudget` remain arithmetic helpers for already checked lengths.
Neither verifies file identity. P48.20 still uses the separate film limit directly.

## Limits and assumptions

- Each clip appears once per episode. The input represents validated whole-file sizes in bytes.
  P48.07 header counts cannot establish these sizes. Release caps are inclusive at 8,000,000
  and 24,000,000 per episode. The title's single film is accounted separately at 12,000,000.
  The table orders excesses by descending bytes then identifier within each size.
  A failed report must block emission. Development prints the same report and permits excesses.
- The cut describes only additions to the existing episode unit. Its 360 files remain required.
  All 540 files share one optional companion. No clips means no companion. The synthetic catalogue
  reserves video_N for the large companion of episode N and excludes that namespace from all
  required files. Real global identifiers, collision checks, counts, hashes, grouping, 60 MB cap,
  manifest roles and install-time opening film placement await P43.03 and P48.20.
- Pass only required files to J's ready check. Verified small files work offline once prior completion
  and upstream access checks hold. The test covers J30 P43.08 readiness. Actual P43.07 access,
  payment, release, ownership, handover, playback and silent fallback UI remain open.
- The coordinator supplies the exact optional manifest entry, effective Lite flag and Wi-Fi fact.
  Recheck an active optional transfer first, including when its new offer is absent. Cancel and
  drain a stale or ineligible one before starting anything else. Route active required transfers
  to J. A transfer in the reserved video namespace marked current is inconsistent.
  Cancel that optional key even if a new edition uses the same unit name. Resume with a fresh
  snapshot after the slot drains. Supply one title and edition across the required catalogue.
  Even a verified next episode and its matching companion can both be stale after replacement.
  A conflicting row blocks the optional fetch and retires an active companion. If no row exposes
  the change, only the coordinator can detect it. The coordinator must pin the version of each
  opened source. This policy cannot authorize playback or invalidate a viewer.
  With the slot empty, J's ordinary demand wins. Consider video only after J is idle and
  every required file of N+1 is verified. Never promote a companion to a required transfer.
  Reclaim verified companions before required files. These decisions perform no I/O.

P36.16 ordinary budgets, P47.02 tier probe, H30 provenance, real packaging, storage, coordinator
ownership, retries, actual transfer and device checks remain open. Keep CAST-01, LOG_ROW, level 0,
2D fallback, all original checks and holds including P25.25, Book 1 GO, approved immutable P26.01,
P26.25, independent P35 and P42 reviews, P42.25 GO and P50 owner GO. No formal acceptance.

# Device report

Choose a dedicated physical test phone via `ANDROID_SERIAL`. Run `tools/device/bench-all.sh --dry-run` for the measurement plan, then `tools/device/bench-all.sh floor` or `tools/device/bench-all.sh reference` from a clean revision. Use Python 3.11 or newer. The benchmark uses the isolated `studio.app.measurements` package unless `APP_ID` overrides it. The 3D stress test uses its existing mid preset on a floor phone. That preset does not qualify the phone for 3D in normal play.

Complete the six memory checkpoints interactively or set `CHECKPOINT_DRIVER` to a private executable taking a checkpoint and package name. Use the real synthetic 2,000-message chat, full screen photo and object viewer. PSS is sampled from one process throughout. Decimal MB use 1,000,000 bytes.

Set `DEVICE_OBSERVATIONS` to a private JSON file with the matching `model` and `android` strings from getprop, full Git `revision`, `tier` observed `lockMs` from title selection to the first visible lock frame, and observed `touchFrames` from the response trace. Include `decodeMs` and `loadMs` from the pack and save timing probes on floor. The boot readiness log is retained only as a diagnostic because it can precede the visible lock. Missing observations leave the report incomplete. No device measurements have been recorded yet.

The runner updates the sections below and writes private logs to `build/reports/device`.
Collect both tiers on the same clean revision before changing the profiles.
The generated table in this file can change between runs. The collector
checks the revision and working tree before and after the drivers.

Keep the original `floor.json` and `reference.json` in that checkout for
`sliceCheck`. Each summary carries the full revision, tier, readings and
driver failure count. A missing file is pending. A present file with the
wrong revision or tier, a missing measurement, a failed driver or a
budget miss fails the check. If the candidate changes, collect new
measurements. Do not relabel an earlier report.

The comparison uses raw values before display formatting. Positive margin
means headroom, a negative margin means a miss. Enter accepted measurements
manually under the matching tier in `docs/budgets-regression.toml` after
review. A positive percentage there means slower or larger.

## Floor

<!-- floor -->
| Metric | Limit | Measured | Margin and status | Phone, Android and revision |
| --- | ---: | ---: | --- | --- |
| Hub cold start · ms | 700 | — | pending-device | pending-device |
| First title lock · ms | 900 | — | pending-device | pending-device |
| Chat frame P95 · ms | 16.6 | — | pending-device | pending-device |
| Janky frames · % | 1 | — | pending-device | pending-device |
| Touch response · frames | 1 | — | pending-device | pending-device |
| Chat PSS · MB | 180 | — | pending-device | pending-device |
| 3D PSS · MB | 260 | — | pending-device | pending-device |
| Pack decode on phone · ms | 30 | — | pending-device | pending-device |
| Save load on phone · ms | 80 | — | pending-device | pending-device |
| Absolute hub return delta · MB | 10 | — | pending-device | pending-device |
<!-- floor -->

## Reference

<!-- reference -->
| Metric | Limit | Measured | Margin and status | Phone, Android and revision |
| --- | ---: | ---: | --- | --- |
| Hub cold start · ms | 400 | — | pending-device | pending-device |
| First title lock · ms | 500 | — | pending-device | pending-device |
| Chat frame P95 · ms | 8.3 | — | pending-device | pending-device |
| Janky frames · % | 0.5 | — | pending-device | pending-device |
| Touch response · frames | 1 | — | pending-device | pending-device |
| Chat PSS · MB | 220 | — | pending-device | pending-device |
| 3D PSS · MB | 320 | — | pending-device | pending-device |
| Absolute hub return delta · MB | 10 | — | pending-device | pending-device |
<!-- reference -->

## Host, packaging and campaign checks

These independent Part 6 measurements use their own build and test reports. Keep the revision with each result.

| Metric | Limit | Measured | Margin | Source |
| --- | --- | --- | --- | --- |
| Apply input JVM P95 | 2 ms | — | — | P07 JVM timing |
| Pack decode JVM | 15 ms | — | — | P06.22 |
| Save load JVM | 40 ms | — | — | P10.08 |
| Whole season search | 10 ms | — | — | P21 |
| Base download | 15 MB | — | — | size-budget.json, baseBytes |
| 3D stack | 6.5 MB | — | — | size-budget.json, stackBytes |
| Episode pack | 60 KB | — | — | size-budget.json, largestEpisodeBytes |
| Mean episode media | 8 MB | — | — | P06.10 |
| Robot campaign | 24,000 runs, zero faults or dead ends, under 90 s | — | — | campaign-final.json |

# P47.22 · Benchmarks by phone

Isolated draft. Each phone is reported separately.
The dry plan lists the phone rows and their proposed sources. No device adapter is connected.
Limits are inclusive maxima unless marked with <. Ms means milliseconds and Mb means decimal MB.
Keep both P47.19 battery readings in their original log until a numeric budget is settled.

No phone runs. All measurements remain open.

## Separate evidence

| Source | Metric | Budget | Status |
| --- | --- | --- | --- |
| P07 | Apply input JVM P95 | 2 ms | not yet measured |
| P06.22 | Pack decode JVM | 15 ms | not yet measured |
| P10.08 | Save load JVM | 40 ms | not yet measured |
| P21 | Season search | 10 ms | not yet measured |
| P25.09 | Base without titles | 15 MB | not yet measured |
| P25.09 | 3D stack | 6.5 MB | not yet measured |
| P06.22 | Episode pack | 60 KB compressed | not yet measured |
| P06.10 | Mean episode media | 8 MB | not yet measured |
| P11.25 | Robot campaign | 24,000 runs, zero faults and dead ends, <90 s on CI | not yet measured |
| P35.04 | Stored result | <6 KB | not yet measured |
| P35.04 | Whole save | <48 KB | not yet measured |
| P35.16 | Bound campaign | 24,000 seasons, zero faults and dead ends, <120 s on CI | not yet measured |
| P36.04 | Micro preview | 32 bytes | not yet measured |
| P39.06 | Arrival notifications | 1 per title per day, 3 across titles | not yet measured |
| P46.06 | Usage queue | 256 KB, 200 batches, 7 days | not yet measured |
| P46.09 | Raw telemetry retention | 30 days | not yet measured |
| P46.10 | Choice shares | at least 50 players, round to 5% | not yet measured |
| P47.09 | Season search index | <3 MB | not yet measured |
| P47.11 | Loaded cues | 6 MB ceiling, stress peak <6 MB | not yet measured |
| P47.17 | Heap delta after seasons 2 and 3 | 5 MB from season 1 | not yet measured |
| P47.18 | Frames drawn at rest in 5 s | 0 | not yet measured |
| P47.20 | Arm64 base with first script | 15 MB retained, ADR bound 18 MB | not yet measured |
| P48.08 | Episode video, small | 8 MB | not yet measured |
| P48.08 | Episode video, large | 24 MB | not yet measured |
| P48.20 | Opening film | 120 s, 12 MB | not yet measured |
| P48.04 | Live decoders | 1 | not yet measured |
| P49.24 | Incremental compile (P49.02) | <300 ms | not yet measured |
| P49.24 | Clean compile | <3 s | not yet measured |
| P49.24 | Route to a reachable line | <2 s | not yet measured |
| P49.24 | Reach check on save | <1 s | not yet measured |
| P49.24 | Check | <60 s | not yet measured |
| P49.24 | Storyboard of one episode | <120 s | not yet measured |

# P47.22 · Every number, second edition

Isolated, offline projection of the Book 1 shell and Python workflow. Use Python 3.11+ and Bash.
From this pocket run the following commands with a new output path and the existing reference.

```bash
bash tools/device/bench-all.sh --dry-run
bash run.sh /path/to/reference /path/to/new-output
```

Use the technical reference at 5318a2bce38e7d2a08aaed51390d89613e977155.
The eight tests read its `tools/device/bench_all.py` declarations and the Floor and Reference
budgets in `docs/book1/slice.toml`. The runner checks shell syntax, saves a dry plan and compares
the blank report against `--template`. This projection never invokes the inherited collector.
Keep that collector, its observations, regression baselines and reports intact at integration.

## How to read the plan

The 26 stages are the eight P25.07 drivers followed by the 17 Book 2 device benchmarks or
profile routes and the P47.19 battery pair. The 60-second minimum cool-down is provisional.
P48.24 is a future, conditional step. Do not start the 3D stack on Lite or substitute a renderer
measurement for stills. Battery requires a true Floor phone. See P47.23 for the other conditions.

Each of 59 proposed phone metrics has one assigned driver. The 32 separate checks keep their
own evidence, including all six P49.24 host timings. Ms means milliseconds, Mb means decimal
megabytes, Percent uses 0–100 and Late is a count of late frames. Use the worst part for a
per-part maximum. Preserve each underlying trace. An em dash means no target available here.
Treat limits as inclusive maxima except explicit strict bounds. Retain the stricter P45.24
under 40 ms, P47.09 under 3 MB and P49.24 timings pending reconciliation with the addendum.
Keep P47.20 at 15 MB pending ADR-0019. Do not infer Lite or Mid limits from another tier.
Only the Lite stress scroll inherits Floor by explicit P47.16 instruction.

The in-memory `numbers` function takes named phone contexts and readings. Use non-identifying
aliases, one build, one date and one physical phone per section. Use exact decimal strings.
A run ID may supply several metrics from the same driver on that phone. The fixture cannot
prove provenance, device identity or completion. The eventual collector must verify these and
keep the raw run beside each ID, including all 50 clip seeks. Unsettled targets reject scored
input. Keep raw observations separately, including both P47.19 brightness and drain records.
Do not overwrite that pocket's report with this empty template.

## Still open

P47.01 and the final budget inventory, per-refresh and tier limits, unbudgeted diagnostics
such as warm and cold offer times, all real adapters, cooling, provenance checks, persistent
report updates and the three physical runs remain open. P47.07, P47.16, P25.07 and P47.19
remain dependencies. No formal BUILD, DEV, integration or acceptance. Keep P25.25, owner GO,
approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW, level 0 and the 2D fallback.

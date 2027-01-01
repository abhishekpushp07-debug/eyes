# P47.22 · Every number, second edition

Isolated, offline projection of the Book 1 shell and Python workflow. Use Python 3.11+ and Bash.
From this pocket run the following commands with a new output path and the existing reference.

```bash
bash tools/device/bench-all.sh --dry-run
bash run.sh /path/to/reference /path/to/new-output
```

Use the technical reference at 5318a2bce38e7d2a08aaed51390d89613e977155.
The 88 tests need sibling drafts P47.07, P47.16, P47.19, P47.23, P48.06 and P48.24.
A standalone preview labels its inventory unchecked. For the inventory check, use run.sh or
set BOOK1_REF to the absolute reference root before invoking the same dry run.
The checked plan reads all eight driver names in order and their exact descriptions, row labels and units by key,
and all nine host checks from `tools/device/bench_all.py` without importing it.
Before printing, it compares all ten Floor and eight Reference maxima in `docs/book1/slice.toml`
with the plan. Keep the exact numeric limits and their integer or decimal types. Missing or
extra limits, a missing file and malformed tables stop the preview. The standalone preview
without BOOK1_REF remains unchecked. The runner checks shell syntax, saves a dry plan and compares
the blank report against `--template`. This projection never invokes the inherited collector.
Keep that collector, its observations, regression baselines and reports intact at integration.

The first eight stages retain P25.07's order. Four scored rows need a separate
`DEVICE_OBSERVATIONS` input even when their scheduled driver succeeds. Both previews
identify them next to their limits. The cold-start log gives `coldMs` and title readiness.
Only an observation of the visible lock supplies `lockMs`. Substituting `readyMs` could
hide a slow lock. Keep the touch trace for `touchFrames` and separate Floor probes for
`decodeMs` and `loadMs`. On Reference only the lock and touch observations apply.

The checked preview compares the pinned observation block in `collect`, including
the environment lookup, JSON load, matching model, Android version, revision and tier,
then the tier guard and positive reading from each matching key. The four observation
keys can change order. A substitution, duplicate, missing identity field or delayed
input stops the preview before the first header. This checks the spelling and structure
of that route. It cannot establish runtime behavior or authenticate the input. At collection,
verify the model, Android version, revision and tier and retain the source and run ID.
These rows remain pending-device.

## Check the original observation values before scoring

In this synthetic draft, a bare `Reading` for any of the four probes now fails.
A 450 ms readiness value could previously pass for a 901 ms visible lock on Floor.
Use the independently retained SHA-256 of the original UTF-8 JSON and keep the
run IDs with their values. From `tools/device`, call the renderer as follows.

```python
report = numbers([phone], other_readings, observations={phone: (saved_digest, raw_bytes)})
```

The draft accepts a P25.07 observation object extended with a non-identifying
`label`, ISO `date` and a `runs` object mapping each probe key to its original run ID.
These fields are local to this draft. Keep the original model, Android version,
full revision and lowercase tier. Use JSON numbers with up to 18 decimal places.
For example, these synthetic values retain the lock failure in the same report
as the successful touch, decode and load readings.

```json
{
  "label": "Entry", "model": "Fixture", "android": "14", "date": "2026-01-02",
  "revision": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "tier": "floor",
  "lockMs": 901, "touchFrames": 1, "decodeMs": 30, "loadMs": 80,
  "runs": {"lockMs": "L1", "touchFrames": "T1", "decodeMs": "D1", "loadMs": "S1"}
}
```

On Reference omit both Floor probes and their run IDs. Omit a phone's entire
capture to leave its probe rows open. Duplicate fields, missing readings, a
different phone or build, and conflicting run IDs reject the batch. The digest
checks consistency with previously saved bytes. It cannot verify the original
observation, physical phone, detected tier or a caller replacing both inputs.
Keep the raw traces independently. No inherited file or collector changes.

The ten scored Book 1 rows may be reordered. Each key must keep its exact label and unit.
Changing chat P95 from ms to s while keeping `scrollP95Ms` once printed the same checked plan.
That change and a swap of the two launch labels now stop the preview before the first header.

Each host label, limit and evidence source must match the pinned Book 1 declaration in order.
For example, changing the base download from 15 MB to 18 MB or using `stackBytes` for that row
now stops the preview before the first header. The plan keeps its more specific wording for the
base download, compressed episode pack and CI campaign. These checks establish no measurements.

Keep one top-level literal assignment each for `DRIVERS`, `ROWS` and `HOST`. The preview checks
driver and row keys before Python can collapse duplicates. A second assignment, a chained
or unpacked target, an assignment expression, an update by index or a deletion stops the plan.
A type annotation alone leaves it unchanged. This static check covers top-level assignments,
expressions and deletions. It cannot trace aliases, method calls, nested scopes or control flow.

The checked preview requires four scripts and three Kotlin names in the K drafts.
For the other 14 routes, stage any available proposal directories beside P47.22 by pocket ID.
It checks both `benchmark/src/androidTest/kotlin` and module-relative `src/androidTest/kotlin`.
Each Book 2 stage shows which names are present. Unstaged means absent from this local set.
A source without its script remains visible. Guidance specifies only a source and battery only a script.
A script missing its specified source, duplicate names across packages or layouts, unexpected
benchmark names and malformed Book 1 declarations stop the preview before the first stage.

At H revision `e2ab372c3bac8671455362cf26032137367ab6b0`, P36.24, P37.24 and P38.24 contain
`ArtBenchmark`, `ObjectsBenchmark` and `AudioBenchmark`. These reduce supplied traces.
None captures a run or supplies the planned script. Even matching filenames cannot verify an
implementation. All device routes and the final inventory remain open.

## How to read the plan

The 26 stages are the eight P25.07 drivers followed by the 17 Book 2 device benchmarks or
profile routes and the P47.19 battery pair. The 60-second minimum cool-down is provisional.
P48.24 is a future, conditional step. Do not start the 3D stack on Lite or substitute a renderer
measurement for stills. Battery requires a true Floor phone. See P47.23 for the other conditions.

Each of 59 proposed phone metrics has one assigned driver. Both the preview and the report
reject a change in ownership even when all metrics still appear exactly once. After the
first header the preview finishes from the same immutable schedule. Keep the original plan,
captures and full signed seed independently. The 32 separate checks keep their
own evidence, including all six P49.24 host timings. Ms means milliseconds, Mb means decimal
megabytes, Percent uses 0–100 and Late is a count of late frames. Use the worst part for a
per-part maximum. Preserve each underlying trace. An em dash means no target available here.
Treat limits as inclusive maxima except explicit strict bounds. Retain the stricter P45.24
under 40 ms, P47.09 under 3 MB and P49.24 timings pending reconciliation with the addendum.
Keep P47.20 at 15 MB pending ADR-0019. Do not infer Lite or Mid limits from another tier.
Only the Lite stress scroll inherits Floor by explicit P47.16 instruction.
Require a positive stressChatP95Ms from P47.16. Keep Mid unscored.

The in-memory `numbers` function takes named phone contexts and readings. Use non-identifying
aliases, one build, one date and one physical phone per section. Use exact decimal strings.
Book 1 run IDs follow the source of the measurement. Keep `scrollP95Ms` and `jankPercent`
on one chat run per phone. Keep `chatPssMb`, `viewerPssMb` and `returnMb` on one memory run.
Combining the fast frames from one failed chat run with the low jank from another used to
pass both rows. Put retries in separate reports. Missing rows stay open.

Give each separate probe its own run ID, distinct from the cold-start log and every other
probe. The schedule groups lock, decode and load with cold start for planning only.
The renderer checks the supplied IDs and cannot detect relabelled runs. The fixture cannot
prove provenance, device identity or completion. The eventual collector must verify these and
keep the raw run beside each ID, including all 50 clip seeks. Unsettled targets reject scored
input. Keep raw observations separately, including both P47.19 brightness and drain records.
Do not overwrite that pocket's report with this empty template.

## Keep the six P47.16 routes together

Previously, a bare Lite chat reading of 16.600000 ms could pass with no run evidence.
Use `numbers(phones, readings, clip_plan=report_plan, stress_summaries=rows)` and omit stress from `readings`.
For each P47.16 Run, keep one fresh `StressRun(phone, run_id, lighter)` object. Reuse
that object by identity throughout its six summaries and original end samples.
Keep retries and different modes in separate reports. Lite requires lighter mode.

    end = StressEnd(source, route_key, pss_bytes, charges)
    row = StressSummary(source, route_key, frame_count, p50_ns, p95_ns, p99_ns,
                        end_pss_bytes, within_budget, report_ms, end)

Take the end from the original trace and all other fields from the corresponding
P47.16 Summary. Use the route's exact key and the original positive process PSS in
bytes. For optional charges use a tuple of picture, picture peak, pool and pool peak
bytes or None. The peaks have independent sampling windows. Zero differs from absent.
The detail table keeps all percentiles in nanoseconds and every route's final memory.
Only scored chat carries a boolean and the exact six-place millisecond string. Keep
both fields None for Mid chat and all other routes. Their budget rows remain open.

Individual stress readings, a missing route, a substituted end sample or a rounded
chat result reject the batch. Each summary and end sample retains its original run,
route, PSS and charges through `dataclasses.replace`. With a visible 256-byte picture
and an eight-byte page on Floor, an interrupted close can leave a peak of 125,829,121
bytes before the retry releases the page. Replacing that peak with 125,829,113 bytes
would hide the crossing. Submit both original records, even if the PSS is unchanged.

Keep the frame count and all three percentiles from that same observation. The
synthetic Floor run F1 failed at 16.600001 ms. Changing P95, the display and
the verdict together once gave F1 a pass at 16.600000 ms. The summary and its
attached end now both retain the original timings. Changing them on a copy
rejects the batch even when the new score agrees with the new P95. Build a new
observation from its own verified bytes for a different run.

Keep the digest of the whole P47.16 block with every route. Two saved blocks
can name the same phone and run while disagreeing on chat by one nanosecond.
When the reader passes the verified digest to `StressEnd` as `_block`, the
summary and end retain it through copies. All six routes on that phone must
then carry the same digest, even if their values match.

Matching all six routes still allowed a complete replacement. The same F1 and F2
labels could produce a pass and a fail where the intended pair failed and passed.
Keep the exact saved run objects and their independently retained lowercase SHA-256
digests on a copy of the six-field P47.23 plan before reading the inputs.

    saved = {first: first_digest, second: second_digest}
    report_plan = dict(plan, expected_stress=saved)

For stress alone, use `report_plan = dict(expected_stress=saved)`. The mapping must
cover every submitted stress run exactly. Missing runs, a new run object with the
same fields, mixed routes or a different block reject the batch before any stress
score. Replay each pair with its own saved mapping. Never derive it from incoming
summaries or bytes. The collector, P47.23 staged checker and `numbers` each copy
the mapping before reading iterators. If a battery or stress source fails, collection
stops with the original exception and no report, even after the last expected row.

Only legacy synthetic examples with entirely hand-built, untagged rows may omit
the mapping. They cannot establish capture identity. A caller replacing the trusted
mapping and the original records together is outside this check.

Copying an earlier build's passing chat row and relabelling
both its run and end sample could hide a failure by one nanosecond. The whole report
now rejects that copy, including when only the day changes. An end sample from
another run or route also fails even if the PSS matches. Use P47.16's
`read_stress` on each original block with its saved run and digest before combining
the six-row sets. This catches accidental reassignment. It cannot authenticate fresh
records or verify the initial mapping, raw frames, milestones, workload or device.

## Keep the two P47.19 intervals separate

The old renderer rejected both observations in the P47.19 fixture because neither
has a budget. To reproduce the new route, run `python3 -B -m unittest discover -s tests -p
'test_battery.py' -v` from `tools/device`. This is the two-interval synthetic example.

```python
from bench_book2 import BATTERY_DRIVER, BatterySample, Phone, Reading, numbers

phone = Phone('fixture', 'Neutral', '14', 'a' * 40, '2026-01-01', 'Floor')
pair = (BatterySample('standard', phone, 'A', 100, True, True, True, 2, 12000, 900000),
        BatterySample('lighter', phone, 'B', 100, True, True, True, 2, 12000, 1800000))
rows = [Reading(phone, BATTERY_DRIVER, 'A', 'standardDrain', '24.000000', battery_pair=pair, screen_ms=900000),
        Reading(phone, BATTERY_DRIVER, 'B', 'lighterDrain', '12.000000', battery_pair=pair, screen_ms=1800000)]
report = numbers([phone], rows)
```

Keep the original P47.19 pair as one immutable tuple in standard then lighter order.
Map each sample's phone alias to the full saved Phone context. The three flags mean
unplugged, saver off and fixed brightness throughout. Copy the completed pass count,
app charge in µAh and screen time in ms. Supply the run ID, six-place display and exact
duration from that mode's report. The renderer recomputes mAh per 30 min from the
integers, rounding half up once for display. It keeps the raw values with both run IDs.

Change only the first reading to `screen_ms=900001` or `run='B'` and the batch fails.
One missing observation, a different tier or a retry tuple on one reading also fails.
Omit both rows to leave the pair open. For a combined P47.23 report, construct the types
from `clip_inputs.bench` and include both readings with the checked clip rows. Only an
actual Floor context is eligible. Both observations remain unscored. The host still has
to establish the alias mapping, route, mode, attribution and uninterrupted conditions.
Keep raw records independently. Changing both the source and projection is outside this check.

## Other routes

P37.14 permits two live objects only on Reference. For pairMb, supply object_route='two-live'
and a positive measured delta strictly below 110 MB to pass. For objectSwitchMs require
object_route='preloaded-live' before timing, never on Lite. The active renderer, P47.21 policy,
and preloaded state must be verified upstream. A numeric comparator alone cannot verify them.
Floor's pair always uses stills. Switch time concerns a single object, conditional on live support.
A phone without the eligible route contributes no scored timing for that route.

Every P48.24 reading needs integer `frame_count` from 50 to 90,000 inclusive, `fixture`
and `seed`. Use a provisional positive Int fixture alias (1 through 2,147,483,647)
and the exact signed Long seed supplied to P48.24, including zero or negative values.
Reserve these three fields for clips. P48.24 returns one run per phone. Keep that run ID
for every clip metric from the phone, even when reporting only some of the metrics. Keep
retries in separate reports and use distinct IDs for different phones. All clip readings must
agree on the build ID, fixture alias, frame count and seed. Playback, step and seek timing traces must
also name the same key frame. P48.24 assumes fixture identity upstream. Keep the verified
alias mapping and all 50 ordered requests with the raw trace.
The lower bound permits 50 distinct seeks. Floor and Reference have positive timing targets.
Lite and Mid have only the drop and seek-error limits. Only submit seekMs with a
wrongSeeksOf50 reading of zero for 50 trials on that same phone in that same run. Keep any
failed frame counts. Do not submit their seek time for scoring. Input order is immaterial.
Attach `seek_trace=SeekTrace(phone, run, fixture, frame_count, seed, key_frame, seeks)` to
seekMs on success or wrongSeeksOf50 on a miss. Pass the independent saved P48.24 plan to
`numbers(..., clip_plan=plan)`.
Use the six named inputs in P47.23, including the original 50 requests. The renderer
copies the saved plan and request order before reading even the first phone. Keep
the full signed seed, since different seeds can yield the same order. Keep ordered triples
of requested frame, printed frame and positive signed Long elapsed nanoseconds. All prints
must match for timing. Submit the slowest elapsed time rounded up to whole milliseconds, even when over
budget. For example, 300,000,001 ns gives 301 ms and fails Floor. No timing can be released
from the aggregate alone. Retain and report accuracy without timing on any miss. P47.23
checks the two accuracy records separately. These checks trust the plan and raw inputs.
For stepBackMs, pass zero-based integer fields `key_frame`, `step_from` and `step_printed`.
Attach `step_trace=StepTrace(phone, run, fixture, frame_count, seed, key_frame, step_from, step_printed, step_ns)`
from the original P48.24 run. Every field shared with the reading must agree. When a saved plan
is supplied its build, fixture, frame count, seed and key frame must also agree. Keep the positive
signed Long `stepNs` as integer nanoseconds and round up to whole milliseconds for the reading.
100,000,001 ns gives 101 ms and fails Reference. 200,000,001 ns gives 201 ms and fails Floor.
`step_from` and `step_printed` must be the following frame and the key frame itself. On a 50-frame fixture,
`key_frame=48, step_from=49, step_printed=48` is the last valid step. Starting at frame 50
is out of bounds. Verify the fixture identity, frame count and key frame upstream.
Invalid inputs reject the batch, including jank above 100%.

For firstFrameMs or droppedPerMin, pass `numbers(..., playback_traces=[entry, everyday])`
with one saved playback record per phone reporting either metric. Supply only the records
used in that report. Build each from a single preserved P48.24 Run and its fixture context.

```python
entry = PlaybackTrace(phone, run, fixture, frame_count, seed, key_frame,
                      first_moving_ns, playback_seconds, dropped)
```

Keep the original positive signed Long `firstMovingNs`, exactly 60 playback seconds and
the nonnegative Int drop count together, even for a single scored row. Match the phone,
run and fixture to each reading and to any supplied plan where applicable. Round the first
moving frame up to whole milliseconds. For example, 600,000,001 ns gives 601 ms and fails
Floor. Only the droppedPerMin reading accepts and requires `playback_seconds=60`. A phone
can contribute its drop count even when its timing has no target. Preserve failures.
Two traces for one phone or a mixture of their results invalidate the report.
The collector remains responsible for the alias mapping and integrity of the original Run.

## Check both synthetic captures before rendering

For complete synthetic P48.24 runs, call the offline collector in `tools/device/collect_clips.py`.
Use the returned Markdown directly. The low-level `numbers` function cannot detect a playback
relabelled with another run's ID. The collector derives all clip readings from the two pinned captures.

```python
from collect_clips import Binding, Opening, Phone, collect_clips

entry = (Binding(entry_phone, entry_alias, entry_run, entry_digest, entry_opening), entry_bytes)
everyday = (Binding(everyday_phone, everyday_alias, everyday_run, everyday_digest, everyday_opening), everyday_bytes)
report = collect_clips(plan, build_id, fixture_sha256, entry, everyday)
```

This entry now covers steps 24 through 26, superseding the clips-only note in the P47.23 README.
When combining these steps, pass the original captures and all observations in one call.
Separate reports can silently accept the same run ID for playback and a battery interval.

```python
report_plan = dict(plan, expected_stress=saved)
report = collect_clips(report_plan, build_id, fixture_sha256, entry, everyday,
                       strict_phone=strict, battery_readings=rows, stress_summaries=summaries)
```

Use the types from `collect_clips.bench` for the P47.19 readings and P47.16 summaries described above.
Supply both battery rows from the same Floor phone, or omit them. Any of the three phones can qualify.
The Strict label alone establishes no tier. Pass its saved Phone on the common build when including
this third phone. Its clip rows stay open. Keep all six stress routes per participating phone and
give each stress run, clip run and battery interval a different ID across the entire report.
Run `python3 -B -m unittest discover -s tests -p test_collect_clips.py -v` from `tools/device`
for the synthetic examples, including collisions and changed capture bytes.

Use this module's Phone type. Keep the two bindings, build alias, fixture digest and the
six-field P47.23 plan separately from the incoming data. Verify the plan with P48.24 first.
Capture digests cover the exact original UTF-8 bytes of each complete synthetic JSON capture.
All digests use lowercase SHA-256 hex. Never derive trusted inputs from the record under test.
The fixture digest identifies the common fixture in the saved alias mapping.
Changing both the trusted record and the capture is outside this check.

Keep each P48.24 opening observation separately with its trusted binding. Use
`Opening(phone, run, build, replay, skipAtNs, exit, exitAtNs, lockAtNs)` with the three
integer aliases, replay false and exit `BEGIN_EPISODE`. All timestamps are nanoseconds
since the same cold launch. The accepted skip must follow or coincide with the first
film frame, followed by the episode exit and responsive lock in that order. Exit may
coincide with either event. The positive interval from skip to lock must match the raw
duration exactly, even if rounding hides the difference. Replay, return to title or
a missing event in a supplied observation invalidates the batch.

A legacy binding without this observation keeps the other diagnostics and explicitly
withholds the skip time. It cannot establish a complete P48.24 run. Never infer an
accepted skip from a duration or the end of the film. The capture digest covers the
original JSON only. The caller retains and verifies the independent opening record.

Each capture is a single JSON object with exactly these fields. Older five-metric projections
omit the diagnostics and must be recaptured and pinned from the complete original Run.
Never supply defaults or combine observations across retries.

| Fields | Meaning |
| --- | --- |
| phone, run, build | Positive Int aliases. Distinct phones and runs, one build. |
| label, model, android, day, tier, revision | Exact Phone strings. Use the full build revision and non-identifying labels. |
| fixture, fixture_sha256, frame_count, seed, key_frame | Saved fixture alias and digest, frame count, signed seed and key frame. |
| firstMovingNs, playbackSeconds, dropped | Original first-frame time, 60 seconds and nonnegative Int drop count. |
| stepFrom, stepPrinted, stepNs | Start frame, printed frame or null and elapsed time. |
| seeks | 50 ordered arrays of requested frame, printed frame or null and elapsed time. |
| beforePssKiB, openPssKiB, closedPssKiB | Positive signed Long memory readings in KiB. |
| playAndStepSeconds | Exactly 600 seconds. |
| startChargePermille, endChargePermille | Integers from 0 to 1000. End cannot exceed start. |
| startDeciC, peakDeciC | Signed Int temperatures in tenths of a degree Celsius. Peak cannot fall below start. |
| coldToFilmNs, skipToLockNs | Cold launch to first film frame and skip to responsive lock screen. |

Keep elapsed times in Ns fields and seeks as positive signed Long nanoseconds. Keep the complete
original Run alongside the report. The collector verifies the pinned bytes before decoding,
derives the five budget rows and passes both traces through P47.23 in one call.
Wrong or unreadable frames withhold the affected time. Miss counts and over-budget values
remain visible. Lite and Mid display valid latencies as unscored and receive only accuracy
and drop scores. Calls without complete diagnostics still reject latencies without targets.

A step that prints a different frame or no readable frame leaves the timing cell empty.
Look below that phone's table for the run ID, starting frame, expected frame and actual
print or unreadable result. The note carries no elapsed time or score. An empty cell
without a note means no step evidence was supplied. Never infer an attempt from that cell.
For staged input, attach the failed `StepTrace` as `PlaybackTrace.missed_step` on that
same phone and run. Supplying a timing alongside it invalidates the batch.

For every missed seek, the collector lists the attempt number (1–50), run ID, requested
frame and actual print or unreadable result under that phone. Frame numbers start at zero.
A null print counts as an attempt. An incomplete capture is rejected, so a missing attempt
cannot turn into an unreadable frame. Any miss withholds the whole run's seek time while
preserving the accuracy count. Step evidence remains independent. A staged accuracy count
without a trace gives no per-attempt details. Use the collector for a single pinned source
of both the checked frame pairs and the full trace.

When staging diagnostics, keep the original playback trace without diagnostics as `source`.
Attach `PlaybackDiagnostics(source, values)` to a copy of that trace, where `values` is
the complete `ClipDiagnostics` record. Submit both firstFrameMs and droppedPerMin for that
phone and run, including zero drops. A missing row, a different run or even a change of
one nanosecond to the source rejects the batch. Without diagnostics, a single playback
row still works when it has a target. Use the pinned collector to check the original bytes.
The renderer alone cannot detect a caller replacing both the source and its observations.

For a staged skip, supply `PlaybackDiagnostics(source, values, opening, phone_id, build_id)`
using the original alias mapping. The collector checks the aliases against the pinned
capture. The low-level renderer must trust the mapping provided.

Up to six additional unscored rows retain each phone's run ID. Both memory deltas use the original
baseline and can be negative. Charge drop and peak temperature rise use the ten-minute
sample. Both film timings round up to whole milliseconds. These observations add no budget
claims or pass/fail decisions.
This verifies consistency against trusted records. No phone or media was accessed and no
device provenance, fixture bytes, capture authority or actual display were established.

## Still open

P47.01 and the final budget inventory, per-refresh and tier limits, unbudgeted diagnostics
such as warm and cold offer times, all real adapters, cooling, provenance checks, persistent
report updates and the three physical runs remain open. P47.07, P47.16, P25.07 and P47.19
remain dependencies. No formal BUILD, DEV, integration or acceptance. Keep P25.25, owner GO,
approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW, level 0 and the 2D fallback.

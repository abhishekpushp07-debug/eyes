# Three phones for the performance checks

This is a planning guide. The benchmark command currently provides an offline preview.
The times below reserve time for a session. They are estimates, with no phone measurements yet.

## Which phones to set aside

| Label | What to look for | What this tells us |
| --- | --- | --- |
| Entry | An entry-level chip and 3 GB of RAM, or 4 GB with the system low-memory flag | Many players will use a phone like this. Can the lighter design play a full season and meet the Floor chat target? |
| Everyday | A recent mid-range phone with a fast display, ideally 90 or 120 Hz | Whether scrolling follows the display, quiet screens stop drawing, and the ordinary phone can step through clips accurately. |
| Strict | A different maker known to delay alarms or stop background apps. Prefer 4 GB and 60 Hz without the low-memory flag if Floor coverage is missing. | Whether a Phase 39 reminder survives idle and reboot with the maker's usual battery settings. Record the detected tier separately. |

Keep the maker's normal settings. Record the detected tier and actual refresh rate before testing.
A 4 GB entry phone without the low-memory flag may be Floor. A fast display alone cannot establish
Reference. If a required tier is missing, borrow a matching phone or leave its rows open.
A forced tier can test behavior but cannot fill a missing device column.
An emulator can check correctness. Only a physical phone can supply a budget value.

## Order for each phone

Preview from the P47.22 proposal directory with `bash tools/device/bench-all.sh --dry-run`.
The command prints a schedule in seconds. It never connects to the phone or changes its settings.
The following steps describe the future approved internal build. Some drivers still need to be written.

1. Reserve 15–30 minutes for `tools/device/first-run.sh`. Use the same build and synthetic fixtures
   on all phones. Check launch health, then wait for the phone to return to its starting temperature.
2. Reserve 3–5½ hours for the future connected `tools/device/bench-all.sh` on each phone.
   Keep at least a minute between routes and wait longer if the phone is still warm.
   The ordered groups below are parts of that one run. Do not run them a second time.
3. Reserve 15–30 minutes for `tools/device/memory-limit.sh` on each supported phone, after the
   ordinary benchmarks. Record the imposed limit and outcome. Restore normal limits and verify
   recovery before other checks. Leave the row open if the system cannot impose the limit.
4. Reserve 20–40 minutes for `tools/device/live-check.sh` on Everyday and Strict, after restoring
   the original settings. Compare ordinary delivery, forced idle and a reboot without reopening.
   Keep the stricter phone's repeat as a separate delay. Check the public lock-screen wording by
   eye and verify that tapping opens day two. Restore any debug override. Keep this P39.24 record
   separate from the timing table.

## Inside the benchmark run

Names below are under `tools/device/` except the guidance test. Times include setup and cool-down.

| Order | Route order | Allow | Phones |
| --- | --- | --- | --- |
| 1–8 | cold-start.sh, bench-chat.sh, bench-picker.sh, bench-search.sh, bench-compare.sh, bench-effects.sh, bench-3d.sh, meminfo.sh | 35–55 min | All three. Keep stills on Lite and record skipped renderer checks. |
| 9–14 | bench-recorder.sh, bench-calls.sh, bench-papers.sh, bench-forensics.sh, bench-stream.sh, bench-case.sh | 25–40 min | All three |
| 15–18 | bench-season.sh, bench-art.sh, bench-objects.sh, bench-audio.sh | 30–45 min | All three. Keep the ten-minute orbit only on eligible phones. |
| 19–22 | GuidanceBenchmark, bench-language.sh, bench-delivery.sh, bench-services.sh | 35–50 min | All three. Compare guidance on and off on Floor. |
| 23–24 | profiles.sh, bench-stress.sh | 35–55 min | All three. Keep profile results with and without compilation separate. |
| 25 | battery.sh | 25–40 min | Floor only. Standard then lighter, two first-day plays each. |
| 26 | bench-clips.sh | 15–25 min | Entry and Everyday when the P48.24 fixture is cleared |

For battery, keep manual brightness fixed and battery saver off. Unplug the phone.
Use separate run IDs and statistics intervals. Retain the app drain and screen time for each mode.
For each phone record the model, Android version, build revision, date and run IDs in its own section
of `docs/book2/numbers.md`. Omit serial numbers and account details. Never average phones together.
The original checks, device proof and owner reviews remain open.

## What to keep for steps 1 and 3

The launch and picker scripts can succeed while these four rows stay open.
For each eligible phone, keep the original traces and each probe's run ID alongside
the separate `DEVICE_OBSERVATIONS` record. Use the tier the phone actually reported.

| Probe | Eligible tiers | Evidence to keep |
| --- | --- | --- |
| `lockMs` | Floor and Reference | Time to the visible lock. The launch log's `readyMs` only records title readiness. |
| `touchFrames` | Floor and Reference | Frames from touch to visible response in the touch trace. |
| `decodeMs` | Floor | Pack decode probe in milliseconds. |
| `loadMs` | Floor | Save load probe in milliseconds. |

Keep the original bytes and an independently recorded SHA-256 digest. The Book 1
collector does not supply that digest or the per-probe IDs. Leave the rows open
when the evidence is missing. The offline example in the P47.23 README uses
synthetic captures and cannot establish a physical measurement.

## What to keep for step 24

Run `bench-stress.sh` once on each of Entry, Everyday and Strict in the approved session.
Use lighter mode on Lite. Give each phone and mode a distinct run ID, separate from the
clip run. Keep retries separate. Save all six routes together for that run, including
chat, board, search, papers, scene and audio. Keep each route's original frames, milestones,
P50, P95 and P99 in nanoseconds, final process PSS in bytes and any recorded memory charges.
Save the SHA-256 digest of the original six-route block separately with its phone,
mode and run ID. A retry can have the same labels and a different result.

Only score chat P95 where a target exists. Keep a failure even by one nanosecond. Mid chat
and the other five routes remain visible as observations. When combining steps 24 and 26,
include the complete summaries for each participating phone with the two checked clip records.
Keep Strict's six routes in its own section. Leave its clip rows open.

## What to keep for step 25

Use a phone detected as Floor. Any of the three phones can qualify. The Strict label
describes the alarm check. If none qualifies, leave both battery rows open.
Keep the standard and lighter readings together under the phone that supplied both.
Record each mode's run ID, fixed brightness, app drain in µAh and screen time in ms.
Keep both mAh per 30 minutes values unscored until a target is agreed.

For one report, submit all three phone records on the same build together. Give the two
battery intervals different IDs from each other and from every stress and clip run on
any phone. Combining separately rendered reports skips this check. Keep the Phase 39
delivery evidence separate.

## What to keep for step 26

Before the first clip run, save one P48.24 plan for Entry and Everyday. Keep the following
inputs with each raw trace, even when a timing has no target. Use distinct phone and run IDs.

| Input | What must match the saved plan on both phones |
| --- | --- |
| `build` | The full 40-character build revision. Keep the link from the benchmark's build alias to this revision. |
| `fixture` | The same provisional clip alias from 1 to 2,147,483,647. Verify and retain its mapping to the actual clip. |
| `frame_count` | The verified number of frames in that clip, from 50 to 90,000 inclusive. |
| `seed` | The exact signed 64-bit seek seed, including zero or negative values. Keep every bit even if two seeds produce the same sequence. |
| `key_frame` | The same verified zero-based key frame with a following frame. Step back once from that next frame and record the printed result. |
| `requests` | All 50 distinct zero-based frame numbers from P48.24 in order. Compare each request by position with the saved list before comparing the phones. |

Before scoring, use P48.24 to regenerate the 50 requests from the saved frame count and seed.
Reject any change in order even when both traces agree with the changed list. Compare the
full seed on each phone separately because different seeds can produce identical requests.

Keep the requested number, printed number or unreadable result, and elapsed time together for
each seek. Never sort the trace or rebuild the plan from a phone's results. If an input differs,
keep the raw run separate and leave the comparison open. A wrong or unreadable print counts as
a miss. Check every reported miss against the same attempt in the original run. A print of
zero is a readable frame. A missing attempt leaves the run incomplete. Report the miss count
and withhold the seek time unless all 50 match on that phone in that run.
Withhold the step time if it did not land on the printed key frame. Keep Lite and Mid
timings unscored. Confirm the physical phones, detected tiers, build, clip and displayed frames
at collection. Matching records alone cannot establish those facts.

## How to check a combined report offline

With both complete clip captures, use the P47.22 collector once. Keep each phone's original
bytes with its independently saved binding. Use the same saved plan and fixture digest for
both. Supply the third phone as `strict_phone`, the Floor pair as `battery_readings` when
available and all six routes for each stress run as `stress_summaries`.
Add an `expected_stress` mapping to a copy of the six-field plan before reading
the results. Pair each saved run object with its independently retained digest.
Never rebuild the mapping from the submitted summaries. A missing phone or
substituted capture must stop the report.

Use `collect_clips.Binding` for each clip and `collect_clips.bench` for the phone, battery and
stress records. The separate staged checker uses `clip_inputs.bench`. The two load their
own record types. Mixing them rejects even phones with identical details. The P47.23 README
gives an offline example using synthetic records. Leave every physical measurement open
until the approved phone runs.

## How to read a paired report

Read each phone's table and notes together. A timing marked `fail` missed its target.
Keep the value and run ID. A dash under Value means no reportable number. Never enter zero
or copy a time from the other phone. Call a timing withheld only when a note for that
phone, action and run explains why. Otherwise leave it open. Strict's empty clip rows
have no such notes because Strict has no clip run.

These excerpts come from one synthetic report. The columns are metric, budget, value,
run ID and status. In run 11 the last seek counted as a miss. Its time stays blank.
The step landed correctly but took 201 ms against a 200 ms limit. Keep that failure.

```text
Entry · Neutral · Floor
| seekMs | 300 | — | — | not yet measured |
| stepBackMs | 200 | 201 | 11 | fail |
| wrongSeeksOf50 | 0 | 1 | 11 | fail |
Skip time withheld for run 11. No opening observation.
- Seek 50 of 50 in run 11 requested 46, unreadable print. Timing withheld.
```

In run 22 all 50 seeks landed correctly. The slowest still exceeded the limit by 1 ms
after rounding up. The step had no readable print, so its time is withheld. Only this
run has a verified opening observation. Its 21 ms skip time has no budget and stays unscored.

```text
Everyday · Neutral · Reference
| seekMs | 150 | 151 | 22 | fail |
| stepBackMs | 100 | — | — | not yet measured |
| wrongSeeksOf50 | 0 | 0 | 22 | pass |
| skipToLockMs | — | 21 | 22 | unscored |
Step back in run 22 from frame 49 expected 48, unreadable print. Timing withheld.
```

An unreadable print records an attempt. If either capture lacks an attempt, the collector
rejects the pair. Retain both originals and keep any retry under a new run ID.

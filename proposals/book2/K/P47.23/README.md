# P47.23 · Three phones

Read `docs/book2/devices.md` alongside the P47.22 preview. The group order follows its 26 steps.
All durations are planning allowances. The phone combinations are suggestions and might leave
a required tier outstanding. No procurement, device, live, store, approval or integration step ran.
P47.22 and the P25.25, owner GO, approved immutable P26.01 and P42.25 GO holds remain open.

From this pocket run `python3 -B -m unittest discover -s verification -v` with Python 3.11+
and siblings P47.22, P48.24 and P48.06 available. It compares all 26 names against the dry plan and
checks the three equipment descriptions, their purposes and the emulator restriction.

## One report from complete captures

For steps 24 through 26, import the P47.22 collector once. Use its `Binding` and `Opening`
for the two original clip captures. Construct all phone, battery and stress records from
`collect_clips.bench`, including the two samples shared by the battery readings and the
run shared by each group of six stress summaries. Keep the plan and digests independent.
Add the saved P47.16 run objects and lowercase SHA-256 digests to a copy of the
six-field clip plan. Include exactly the stress runs expected in this report.

```python
import collect_clips

plan = dict(clip_plan, expected_stress={first: first_digest, second: second_digest})
report = collect_clips.collect_clips(plan, build_id, fixture_sha256, entry_capture, everyday_capture,
                                     strict_phone=strict, battery_readings=[standard, lighter],
                                     stress_summaries=summaries)
```

Each capture is a pair of its saved binding and original bytes. Supply the actual Floor
phone's battery pair or omit both readings. Only Entry and Everyday can contribute clips.
Use the returned report directly so one check covers all run IDs.

The collector and the staged checker load the same definitions separately. Their classes
have different identities. Mixing a `clip_inputs.bench` phone, reading or summary into the
collector fails even when every field matches. Build each report's records together.
From this pocket, run the example with the P47.22 synthetic fixtures and no device.

```bash
python3 -B -m unittest discover -s verification -k test_pinned_report -v
```

## Check staged records

For step 26, `verification/clip_inputs.py` checks two synthetic records against a saved plan.
Pass `check_clip_inputs(plan, entry, everyday)` the six named inputs in the guide as a dictionary.
Each phone supplies a tuple of its P47.22 `wrongSeeksOf50` Reading, key frame and 50 ordered
(requested, printed) pairs. Use None for an unreadable print. Keep original timings with the raw run.
The check recomputes the order with P48.24 and verifies both traces, the full signed seed
and each reported miss count before calling P47.22. It cannot establish whether the plan,
physical phones, fixture mapping or observations are genuine. The P48.24 fixture and key frame
checks remain separate.

### Include the observations for steps 1 and 3

Pass the complete P47.22 observation objects to the staged checker in the same call
as the clip records. Use `Phone` objects from `clip_inputs.bench` and the independently
saved digest and original UTF-8 JSON bytes for each eligible phone. In this example
Strict was detected as Floor.

```python
report = check_clip_inputs(plan, entry, everyday, strict_phone=strict,
                           observations={strict: (saved_digest, raw_bytes)})
```

Keep the model, Android version, revision, lowercase tier, label, date and `runs`
mapping described in P47.22. Floor needs all four probes. Reference needs only
`lockMs` and `touchFrames`. Omit a phone to leave its probe rows open. Individual
probe readings, incomplete captures and IDs shared with a clip, battery interval
or stress run invalidate the batch. The checker copies the saved mapping before
reading the other inputs. P47.22 checks the bytes and scores all rows together.

This option belongs to the staged checker. The complete clip collector above still
covers steps 24–26. Keep those reports separate. Only a host with original traces
and independent run records can verify the source. Book 1 supplies neither the new
IDs nor the digest. Never create missing evidence from the submitted readings.

### Include other staged evidence

For per-attempt miss details, attach the P47.22 `seek_trace` to the failed accuracy row.
The 50 requests and prints must agree by position with the checked pairs, even when the
total number of misses is identical. Use `collect_clips` for complete pinned captures.

Use the Markdown returned by `check_clip_inputs(plan, entry, everyday)` for an accuracy-only
report. For a wider report pass `readings=rows, playback_traces=traces` in the same call.
Include step 24 with `stress_summaries=summaries` for any participating phone. Build the
six P47.22 summaries per run using `StressRun`, `StressEnd` and `StressSummary` from
`clip_inputs.bench`. Keep the same run object throughout those six rows and in the
`expected_stress` mapping. A missing run, a different capture or a run ID shared
with a clip invalidates the report. Omit both the mapping and summaries to leave
stress open. Untagged hand-built examples remain synthetic only.

The staged checker copies the plan, expected digests and request order before
reading either phone record or any iterator. Before reading supplementary iterators,
it copies each phone's 50 request and print pairs and any attached `seek_trace`
triples, including elapsed nanoseconds. It checks the original accuracy Reading
objects by identity and renders from those saved triples. A missed print still
requires a positive elapsed time in the signed Long range when a trace is supplied.
The report withholds seek timing for that run. For 50 correct prints, the checker
copies the `seekMs` trace as soon as the readings iterator yields that row. Later
changes to the event buffer cannot move the slowest seek across a budget cutoff.
The checker cannot verify changes made before a row is supplied.
Use the current P47.22 renderer. Keep all original records independently.
Supply each clip phone's original accuracy Reading object exactly once, in either order, alongside
any other readings for those phones. The check consumes the iterables once and renders that
batch with the saved plan. Keep a failed count and omit its seek time. Use the returned report
directly. A separate call to the P47.22 renderer cannot verify the raw accuracy records.

If a readings, playback or stress source fails while opening or yielding records,
the checker propagates the original exception, stops before the next source and
returns no report. This applies even after the last expected row has arrived.
A non-iterable argument raises `ValueError` naming that argument. Omit `readings`
to use the two accuracy rows alone. Explicit `None` or an empty source stops the
check before playback. Supply fresh captures for a retry because a one-shot
source may already be exhausted.

For an iterable with a length, the checker records its count before opening it.
It rejects early exhaustion and the first extra row. A source promising two
battery readings or six stress summaries cannot silently yield nothing and
leave that section open. A one-shot source may count down as it is read.
Unsized iterators still work, but the checker cannot detect a silent end
without a separate expectation. Preserve the saved stress plan independently.

For indexed sources using Python's fallback or the default iterator from
`collections.abc.Sequence`, supply an accurate `__len__` so a
missing field inside a row cannot silently end the report. The checker reads
each declared index once, propagates even `IndexError` and `StopIteration`
within that range, and rejects an extra row at the boundary. Without a length,
Python treats either exception from `__getitem__` as normal exhaustion. Use
a distinct error such as `ValueError` for missing data in an unsized source.

### Include the third phone in a staged report

Pass the saved third `Phone` from `clip_inputs.bench` as `strict_phone`. Use a distinct
label, the same build and the actual detected tier. Strict can supply stress and other
non-clip rows. Only Entry and Everyday supply clips. Omit the argument for two phones.

```python
report = check_clip_inputs(plan, entry, everyday, strict_phone=strict,
                           readings=[entry[0], everyday[0], standard, lighter],
                           stress_summaries=summaries)
```

Here `standard` and `lighter` are the two P47.22 readings for one Floor phone. Build
both with the same original battery pair using the types from `clip_inputs.bench`.
Omit both if the pair is unavailable. A single call checks run IDs across all supplied
phones and drivers. Separate calls have no shared history. The host must verify the
phone identities, detected tiers and original observations.

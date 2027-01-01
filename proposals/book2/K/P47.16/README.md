# P47.16 · Stress run plan

From the checkpoint run `bash K/P47.16/run.sh lib fresh-output` using JDK 17+, Bash and
the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. The runner executes ten JVM checks and
supplies the classpath for `tools/device/bench-stress.sh --dry-run`. The plan goes to
`fresh-output/plan.txt`. Other arguments fail. Nine paired report checks also require
Python 3.11+ and sibling drafts P47.05, P47.10, P47.15, P47.22, P47.23, P48.06 and
P48.24. Only the verification host compiles the page dependencies. It uses a four-tier
stand-in for P47.02. No device is accessed.

Use a fresh Run per verified phone, build, workload revision, mode and run ID. For each
route supply the observed milestones in order, every positive frame duration in ns, and
final process PSS in bytes. Keep the raw evidence by route outside this reducer. Require
lighter mode on Lite. Keep lighter and standard observations separate on other tiers.

Keep the original `EndSample(run, route, pssBytes, charges)` with its trace. Pass its
`pssBytes` as `endPssBytes` and the sample as `end`. Existing PSS-only callers get a
sample at trace construction. Copying a trace preserves this sample. Reject a changed
run, route or PSS unless the host supplies that observation's own sample. This catches
accidental relabelling. It cannot verify a newly constructed sample or prove its origin.

Optionally record `Charges` at the same stop on one serialized owner. Use a registered
P47.04 cache inside the P47.05 picture pool. Read the following after the host's ordinary
foreground check and before another change. Do not call check again for measurement.
The owner still has to apply any backdrop removal or switch to stills at the next safe point.

| Field | Source in bytes |
| --- | --- |
| pictureBytes | TierBuckets.accountedBytes including pending reads |
| picturePeakBytes | TierBuckets.peakBytes |
| poolBytes | BudgetAction.remainingBytes including pictures once and separate reservations |
| poolPeakBytes | MemoryBudget.peakBytes |

Each peak covers its own sampler's lifetime. A temporary verification copy may enter
the picture peak between pool samples. Never add the peaks or compare their order.
Zero charges are possible after cleanup. Retain over-budget readings. No charge or peak
can stand in for a positive process PSS or establish an allocation peak on the phone.

Use P47.15 synthetic ordinals. Traverse thread zero from newest to oldest and back. Verify
300 pins before opening the picker. Search all sources separately for the three tokens.
Open papers 0 through 19 consecutively, then measure ten open and close cycles of scene
zero as a separate route. Keep the reveal active through a full minute and measure that
minute only. The validator accepts an elapsed reveal of at least 60 seconds.

Report nearest-rank P50, P95 and P99 for each route, with no interpolation or averaging.
P47.01 and P47.22 supply inclusive chat P95 ceilings of 16.6 ms on Lite and Floor and
8.3 ms on Reference. Only those chat rows project an exact decimal reportMs. Preserve
failed readings. Mid chat, all other frame targets and final memory remain unscored.
A missing target never counts as a pass. PSS and nearest rank are provisional choices.

## Paper input for the paired checks

For each run, open the first twenty P47.15 ordinals in order. Each document uses a new
P47.10 layout in one registered P47.05 pool. Critical pressure leaves the visible eight-byte
drawing. Check that closing every document releases its handles once and preserves all
offsets, including the final extent beyond the signed 32-bit range. On paper 19 a previously
unreported pin raises the pool total to one byte above hard. Interrupt the first close
with an unavailable meter. Record the milestone only after the retry succeeds.

The final foreground check must retain the request for stills and backdrop removal.
Export zero end pool bytes and the sampled pool peak separately. The fixture loads no
pictures and uses zero for both picture fields. PSS, page costs, heights and frames
are synthetic. This verifies accounting through report generation only.

## Check two synthetic stress runs together

`verification/PairedStress.kt` writes five synthetic runs to `fresh-output/paired.txt`
using the Kotlin reducer and each trace's original end sample. Each block ends before
the blank line separator. Save the SHA-256 digest of each block with the corresponding
`collect_clips.bench['StressRun']` before mixing inputs. The Kotlin Run itself carries
only tier and mode. The host supplies the full phone context and run ID in the header.

Use `verification/stress_inputs.py` with P47.22's `tools/device` on the Python path.
Call `read_stress(source, digest, raw)` per phone with that saved object, lowercase hex
digest and original block bytes. Before reading the inputs, keep the exact run objects
and trusted block digests on a copy of the P47.23 plan. The paired test uses five fixed
digests saved separately from the Kotlin output. Never compute the expected values from
the bytes under test.

    saved = {first: first_digest, second: second_digest}
    report_plan = dict(plan, expected_stress=saved)
    rows = read_stress(first, saved[first], first_bytes) + read_stress(second, saved[second], second_bytes)
    report = collect_clips(report_plan, build_id, fixture_digest, entry, everyday, stress_summaries=rows)

Use the matching P47.22 collector and renderer. Older versions ignore the saved plan
field and can score an entirely different pair with the same run labels. Inspect each
phone separately. Two Floor P95s of 16.600001 and
16.599999 ms yield a fail and a pass. Their mean would hide the failure. Untargeted
routes retain their detailed observations while the budget cells stay open. Mid chat
also stays open at the failing Lite time.

The reader attaches the verified digest to each end sample. P47.22 keeps it on
both the summary and the end, so all six routes must come from the same block.
In the synthetic F1 pair, the second block changes chat from 16.600001 ms to
16.600000 ms and papers from 16,600,004 ns to 16,600,003 ns. Taking its passing
chat and keeping the first block's papers now rejects the batch. Each original
block can still be replayed separately with its own saved digest in the plan.

This verification fixture catches accidental changes to saved bytes or phone mappings.
It cannot authenticate a caller replacing both a capture and its trusted records.

Host verification of provenance, UI progress, frame coverage and timing remains open.
Preserve P47.04, P47.09, P47.10, P47.15 and P25.07. Real workload, Android Macrobenchmark
build and three physical runs remain open. No formal BUILD, DEV, integration or ledger
result. Retain P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42
reviews, P42.25 GO, chapter holds, CAST-01, LOG_ROW, level 0, 2D fallback and P50 owner GO.

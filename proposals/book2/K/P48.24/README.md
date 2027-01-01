# P48.24 · Offline measurement contract

From the checkpoint root, use a fresh output path, JDK 17+ and the existing Kotlin 2.5.0
compiler, stdlib, supporting jars and JUnit 4.13.2 in lib.

```sh
bash K/P48.24/tools/device/bench-clips.sh --dry-run
bash K/P48.24/run.sh lib build-clip-bench
```

In a checkout use proposals/book2/K. The shell prints a plan and rejects other invocations.
The runner compiles only a stdlib projection at the planned androidTest path, then the
isolated JVM tests with the sibling P48.21 FilmGate. No Gradle or Android build.
No device connection, media or file collection.

## Inputs for a later collector

Treat the two arguments as Entry and Everyday from P47.23. Use distinct positive, synthetic
phone and run aliases, one positive build alias, the same fixture, verified key frame and seed.
Keep actual physical provenance separate. Reject emulators, tier overrides, stale runs, mixed
fixtures and substitutes for moving video at collection. Preserve raw data including all requests.
The draft checks alias consistency only. It cannot prove the observed phone, tier or pixels.

- Measure monotonic nanoseconds from tap to first moving frame. Use 50 distinct seeded
  zero-based requests in order. Time each from finger lift to the exact printed frame.
  A wrong or unreadable number counts against accuracy and withholds the seek time.
  Start one frame after the chosen key frame. Time a single step back to that printed key
  frame. Withhold the time on mismatch. Store raw observations even on failure.
- Count drops during 60 seconds of playback. Record PSS before opening, while open and
  after closing in KiB. Compare both against the original reading, retaining signed changes.
- Play and step for 600 seconds unplugged. Record charge loss in parts per thousand and
  peak rise in tenths of a degree Celsius from baseline. Time cold launch to first film
  frame and skip to a responsive lock screen. The six diagnostic rows have no targets.
- Use the worst of 50 seeks. Round times up to whole ms so one ns above a limit fails.
  For the five P47.22 keys keep the detected tier and the 50-attempt denominator.
  Lite and Mid have no approved latency thresholds. A null target leaves a row unscored.
  A null value means exact display failed. Never substitute zero for either.
  With either field absent, `withinTarget` is null. Only a measured value over its
  maximum returns false. A missed seek still fails `wrongSeeksOf50` on every tier.

For example, one unreadable seek on Floor withholds `seekMs` even with a 300 ms target.
An exact 200,000,001 ns step in that run still fails at 201 ms. On Reference, 50 correct
seeks with a slowest time of 150,000,001 ns fail at 151 ms even if an unreadable step
withholds `stepBackMs`. Keep the missed prints in the trace for P47.22's per-run notes.
P47.23 explains how to distinguish these notes from a phone without an attempt.

The fixed sample order, timing aggregation, PSS method, units and temperature statistic
are draft choices. Before integration agree on capture points, trace identity, sampling,
cool-down and the P47.22 adapter. Preserve P48.12/.17/.19/.21/.23 and P47.23. BUILD
remains open and DEV pending-device, including two real phones and 50/50 printed seeks
on each. Keep P25.25, Book 1 owner GO, immutable approved P26.01, P26.25, independent
P35 and P42 reviews, P42.25 GO, chapter holds, P50 owner GO, CAST-01, LOG_ROW, level 0
and 2D fallback. No acceptance or ledger change.

## Verify both opening visits

Pass the two original runs and their separate observations to
`compare(frameCount, seed, keyFrame, entry, everyday, entryOpening, everydayOpening)`.
Keep each `Opening(phone, run, build, replay, skipAtNs, exit, exitAtNs, lockAtNs)`
with its original capture. The raw Run fields stay unchanged. Use the same phone, run
and build aliases and nanoseconds from the same cold launch throughout each visit.

- Record the accepted skip on the automatic visit. Leave the skip time absent after
  natural completion or missing media, even when P48.21 starts the episode.
- Record the delivered P48.21 exit and its time once. Require BEGIN_EPISODE.
  A replay skip returns RETURN_TO_TITLE. A missing exit or a title exit invalidates
  the comparison even with an apparent lock response.
- Record the first responsive lock separately. Require first film frame ≤ skip ≤ exit
  ≤ responsive lock. The positive lock minus skip interval must equal skipToLockNs
  before rounding. Preserve incomplete raw runs separately. Never substitute a title response.

For the isolated JVM fixture, keep one active
`FilmOpening(owner, gate, phone, run, build, boundAtNs)` per title-bound P48.21
gate before its first skip. Record registration on the visit's monotonic clock.
Use zero only for a binding present at launch. Let the fixture own checkpoint
refreshes. Its `owner.save(gate)` calls replace the latest checkpoint. On the same
thread, send skip and exit requests through `skip(atNs)` and `takeExit(atNs)`.
Deliver the first responsive lock to `responsiveLock(atNs)` on that same visit.
An ignored second skip at 1,006 ms cannot move a 1,000 ms skip to make a 1,020 ms
lock look 6 ms faster. An interrupted or repeated exit cannot erase a delivered one.

Keep each gate with its callbacks. Pass `entryVisit.forGate(entryGate)` and
`everydayVisit.forGate(everydayGate)` directly to `compare`. Two visits can have
identical observations. Check gate identity before exporting the observation.

When discarding a host, call `visit.retire()` on its current binding before
reconstructing the host. This disables callbacks and handoffs on that visit
without changing the gate or erasing a completed interval. A separate host
cannot retire the original gate, even from a checkpoint with the same title.
Bind a fresh visit on the new gate. It must observe its own skip and exit.

Keep bound callbacks (`visit::skip`, `visit::takeExit`, `visit::responsiveLock`)
with their original visit. For queued dispatch through a changing listener,
capture the original `FilmOpening` as `source` at registration. At delivery, use
the current listener's `skipFrom(source, atNs)`, `takeExitFrom(source, atNs)`
and `lockFrom(source, atNs)`. Never look up the source at delivery.

If replacing a listener before the first skip, retire the old binding and create
a new one even when the host, gate and run aliases stay the same. A queued skip
from the old binding leaves the film open. Its exit returns null and leaves
the pending exit for the new binding. Its lock cannot complete the interval or
displace the first genuine response. The same rules apply after reconstruction.

For same-process replacement between a call ending and foregrounding, use
`owner.replaceFilm` with the latest checkpoint so the remaining interruption
survives. Bind the successor at its own registration time. Even with the
right source, an earlier skip or exit cannot consume the action. An exit
before an accepted skip cannot consume navigation either. Equal timestamps
are valid in delivery order. A changed edition closes without a skip and
can deliver its pending exit once the last interruption clears. It supplies
no skip interval. A cold start uses its own clock and a fresh observation.

If the listener detaches after an accepted skip but before the exit, retire
it immediately. Let the gate keep its pending destination while the call or
background interruption clears. With no listener, leave the exit pending.
A fresh listener on this gate or its replacement can take the exit once.
Keep the skip on the old observation and the exit on the fresh one. Neither
can supply a lock interval. Withhold the comparison even when the other phone
has a complete sample. An interruption alone, with the listener still attached,
keeps the original skip and can yield a valid interval after delivery.

When rebuilding after skip but before delivery, save the pending visit and
retire the old binding. The discarded host still owns its gate. Forwarding
a queued exit directly to that gate can start the episode twice. Pass the
original binding to `takeExitFrom` on the new listener. Only the fresh request
can deliver once interruptions clear. Save the delivered visit immediately
and use that save on the next restart. The old skip and the new exit remain
separate observations even if the lock responds.

If the saved skip was on a replay, restore the pending visit with the currently
installed edition, or null if the film is gone. Do not request another replay.
After the app returns to the foreground, the fresh listener must deliver
RETURN_TO_TITLE once, even if the edition changed. Save that delivery before
reopening with the original film. A title response supplies no lock interval.
Keep the replay out of the comparison even if a lock callback arrives.

If a call and backgrounding interrupted a replay before skip, restore both
interruptions with the saved visit. Only an exact edition match may offer
the saved position after both clear. A different version of the same length
closes the replay without a seek or accepted skip. Deliver RETURN_TO_TITLE
once, then save it. A late lock from the automatic visit cannot supply a
timing for either replay. The next explicit replay starts at zero.

After a delivered automatic skip exit, a same-process replacement can keep waiting
for the lock. Call `visit.replaceForLock(film, atNs)` with the same verified edition
and the handoff time. Use the returned gate and visit together for subsequent
callbacks and comparison. The fixture calls the current owner's `replaceFilm`.
The old visit stays incomplete. A null result grants no transfer. A direct
replacement, a separate binding or a restart cannot recover a pending interval.

After delivery the gate stays CLOSED even during a call or while backgrounded.
Neither clearing the interruptions nor restoring a delivered visit establishes
a responsive lock. Forward only an independently observed response from the
current binding. The fixture trusts that observation and cannot infer screen
readiness from the gate. A handoff shares the pending observation with the old
binding, so even identical observations cannot authorize its queued callbacks.
Keep the original skip time through interruptions. Without a response, leave
the interval incomplete.

If the host is rebuilt after one interruption clears, retire the current binding
even if it received the skip and exit through a handoff. Supply the remaining
interruption when reopening the saved visit. The delivered checkpoint prevents
a second exit. It carries no skip or exit times. A queued lock from the retired
binding cannot restore them. Even a genuine response on the rebuilt host leaves
the comparison incomplete.

A lock must be at or after delivery and the latest handoff, strictly after skip.
Ignore earlier timestamps without consuming the first valid response. Keep that
first response even if a later callback carries a smaller timestamp. Withhold
incomplete observations from comparison. A valid 20 ms lock remains unscored
even when a 300,000,001 ns Reference first frame fails its separate target.
Supplying raw observations directly still trusts the caller. No serialized
field proves gate identity, navigation or lock responsiveness.

## Check a synthetic plan before comparing phones

With sibling P48.06 present, run from P48.24 using Python 3.11+.

```sh
python3 -B -m unittest discover -s verification -v
```

Call `verification/clip_plan.py`'s `check_clip_plan(measurements, plan)` with the raw
P48.06 synthetic clip input and the saved six-field P47.23 plan. It raises ValueError on
inconsistent input. Run this before P47.23 compares both traces against that same plan.
A reversed plan can match both traces. The independent check replays ClipBenchmark's
50 draws from the frame count and signed seed. Keep all seed bits for trace comparison
because Java Random uses only 48. Never replace the saved order with the replay.

The P48.06 check includes every declared still in order, the partial final second and
minimum pixel capacity. With either size eligible, use a declared key frame common to
both sizes with a following frame. The check cannot authenticate the build or fixture
alias, read headers or pixels, verify the packing layout or prove actual display.
The P48.23 example uses 500 frames at 25 fps. Stills never count as printed seeks.

## Export the checked visit

Take the raw trace, frameCount, full signed seed, keyFrame and opening from the same
returned Report. Compare those values and the ordered requests against the independently
saved plan and visit before export. Two seeds differing by 2^48 can produce identical
requests. Shifting all opening events by one nanosecond preserves every duration.
Neither the request list nor the rounded rows can recover the missing identity.

Keep the original phone metadata, build revision, fixture alias and digest, capture digest
and independently observed opening outside the report. Check all eight opening fields,
including absolute offsets from launch. Keep the raw integer units in the trace and
the separate opening alongside it. Never reconstruct either from the scored rows.
This offline comparison cannot verify the source of a supplied plan or event.

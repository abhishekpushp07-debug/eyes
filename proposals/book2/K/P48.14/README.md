# P48.14 · Binding clip answers

Isolated JVM proposal. Run after P48.13 with JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2
jars. From the checkpoint root, with fresh output directories, run

```sh
bash K/P48.13/run.sh lib build-time-targets /path/to/reference
bash K/P48.14/run.sh lib build-time-binding build-time-targets/model
```

Use `proposals/book2/K` in a checkout. The second runner consumes the projected P48.13
model only. The compiler has no engine, media or Android dependency.

Call `bindStripTimes` once per choice and resolved clip with P48.07 validated facts and
a P48.06 strip containing exactly frames 0, fps, 2 × fps and so on below frameCount. Supply
all its options in source order. Pass P48.10 region lookup for that same clip, checking
visibility at each frame including both ends. Keep inputs stable. Refusal reports the
zero-based option index and a provisional diagnostic. Publish
no options from that choice until all groups succeed.

- Proposed decimal inputs have 1–64 characters, digits with an optional fractional part.
  Reject negative, malformed or out-of-clip positions before conversion. A tolerance
  cannot exceed the clip duration. Positions floor to the visible P48.05 frame.
- Test the half-second minimum before rounding the tolerance up to whole frames.
  At 25 fps, 0.5 seconds gives 13 frames. Require at least one second between a stretch
  or region's endpoints before flooring. The edge rule applies to the declared moment.
- Reject options when some submission would satisfy both. Moments include endpoints.
  For stretches both endpoint windows must intersect. Regions must share the exact
  ID and at least one frame. Different forms cannot match. Confirm these choices before
  assigning the diagnostic codes or wire fields.

The underlying `bindTimes` handles frame-only rules first. It alone cannot guarantee
answerability in 2D. After those checks, `bindStripTimes` refuses the first moment,
stretch endpoint or visible span without an actual still inside its inclusive window
with `BIND_TIME_NO_STILL`. At 24 fps for 120 frames the last still is 96. A tolerance
of 12 frames includes frame 108 and excludes 109. Never assume frame 120 exists.

Only synthetic typed inputs and a visibility callback were tested. Real P48.10 resolution,
P48.13 dispatch and serialization, P26.06 parser and source locations, P40.02 skills,
P40.08 hints, exhaustive tables, bindings and forms documentation remain open. Preserve
F0 minor ownership, level 0, 2D stills, CAST-01, LOG_ROW, P25.25, Book 1 owner GO, approved
immutable P26.01, P26.25, independent P35 and P42 reviews, P42.25 GO and P50 owner GO.
No JVM or DOC acceptance, ledger, media or title evidence.

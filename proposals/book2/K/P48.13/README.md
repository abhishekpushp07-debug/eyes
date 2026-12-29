# P48.13 · Answers in time

Isolated JVM proposal for the three submitted values and directional predicates. From the
checkpoint root, with JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars, run

```sh
bash K/P48.13/run.sh lib build-time-targets /path/to/reference
```

In a checkout use `proposals/book2/K` in place of `K`. Use a fresh output directory. The
runner verifies Ids, Target and Targets from technical pin 5318a2bce38e7d2a08aaed51390d89613e977155.
It projects the AssetId value constructor and Target with its still Hotspot from those sources
without serialization. It compiles the model first, then the predicates and tests against that
output. The original matcher is inspected and hash checked only. No existing files change.

- Pass the authoritative frame count for the declared clip. P48.05 uses zero-based frames.
  Validate times before converting. There is no clamping, time conversion or media access here.
- Moment and Stretch declarations accept submitted targets with an option-owned tolerance in
  frames, inclusive at both edges. Stretch checks each end and rejects reversed ranges. An
  ordered single-frame selection is allowed here. P48.14 owns authoring limits and diagnostics.
- A region option supplies the clip, exact region ID and inclusive visibility span. RegionAt
  carries the actual selection. The proposed RegionId wraps P48.10's string locally until the
  shared owner assigns it. Names are case sensitive. Wrong forms and malformed ranges miss.
- Keep ordinary value equality exact. The P08.10 matcher falls back to equality and recurses
  into Against and Sequence. Integration must pass the declaration's constraints at the correct
  nested position, coordinate with G P26.05 and audit all exhaustive consumers. Keep these
  additions separate from the pinned Targets.kt. No upstream target or wire change is made.

G P26.05, real VM dispatch, compiler binding and region validation, serialization, F0's shared
P48.09 minor, old reader refusal, Episode 1 byte equality and full Gradle checks remain open.
Only synthetic JVM cases ran. The named forms, gestures and Law 13 were unavailable at the pin.
No acceptance, ledger or title evidence. Preserve level 0, 2D stills, CAST-01, LOG_ROW, P25.25,
Book 1 owner GO, approved immutable P26.01, P26.25, independent P35 and P42 reviews, P42.25 GO
and P50 owner GO.

# P48.10 · Moving regions and writer text

Isolated Kotlin/JVM draft. Supply existing Kotlin 2.5.0 and JUnit 4.13.2 jars, JDK 17+,
a fresh output directory and the technical reference 5318a2bce38e7d2a08aaed51390d89613e977155.
From the checkpoint root run

```sh
bash K/P48.10/run.sh lib build-clip-binding /path/to/reference
```

Use proposals/book2/K instead of K in a checkout. The runner verifies Book 1 Geometry
and ArtBinding, extracts the Region declaration and supplies two ProblemCode values.
It compiles those with K's P48.07 facts and P48.05 clock in one scratch module. Only
the test references the clock. The synthetic measurements contain no media.

The optional fourth runner argument locates K with P48.05 and P48.07. The clip binding
retains its 90-second ceiling, speech requirement, debts and key assignment. The shared
timedRows reader checks text and timestamps only. Each caller must check its own duration
and required tracks before publishing any rows.

The draft consumes resolved typed fields and writer strings. See docs/bindings.md.
Run problem on stable input before sampling or reading rows. Bounds and overlap use
Book 1 geometry at every visible frame. The supplied touch threshold is in small-source
pixels, 48 in these tests. The polygon test checks width along edge normals. Concave
interiors may still be hard to touch. Actual layout, density, zoom, accessibility,
complexity limits and physical target checks remain open.

The text key callback must receive episode context from P42.02. Test keys only check
row coverage, uniqueness and order of assignment. Spoken clips require a speech row.
All clips require descriptions in release. Missing files produce writer debts even
in development. The proposed format and diagnostics need owner reconciliation.

P48.09 message matching, actual anchor resolution, TOML and file intake, asset and
duration comparison, P38.06 marks, P38.07 sound decisions, P42 keys and translations,
report wiring and real release enforcement stay open. No title, device or acceptance
evidence. Preserve CAST-01, LOG_ROW, level 0, 2D stills, P25.25, Book 1 GO, approved
immutable P26.01, P26.25, independent P35 and P42 reviews, P42.25 GO and P50 owner GO.

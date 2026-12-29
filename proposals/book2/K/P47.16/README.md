# P47.16 · Stress run plan

From the checkpoint run `bash K/P47.16/run.sh lib fresh-output` using JDK 17+, Bash and
the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. The runner executes five JVM checks and
supplies the classpath for `tools/device/bench-stress.sh --dry-run`. The plan goes to
`fresh-output/plan.txt`. Other arguments fail. No device collector is invoked.

Use a fresh Run per verified phone, build, workload revision, mode and run ID. For each
route supply the observed milestones in order, every positive frame duration in ns, and
final process PSS in bytes. Keep the raw evidence by route outside this reducer. Require
lighter mode on Lite. Keep lighter and standard observations separate on other tiers.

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

Host verification of provenance, UI progress, frame coverage and timing remains open.
Preserve P47.04, P47.09, P47.10, P47.15 and P25.07. Real workload, Android Macrobenchmark
build and three physical runs remain open. No formal BUILD, DEV, integration or ledger
result. Retain P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42
reviews, P42.25 GO, chapter holds, CAST-01, LOG_ROW, level 0, 2D fallback and P50 owner GO.

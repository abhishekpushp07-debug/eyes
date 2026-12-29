# Local place reports

From the repository root use JDK 21, LIB and SERIAL as in P30.02, then run
`bash proposals/book2/F/P30.18/check.sh`. The harness extracts the pinned CSV writer
and the same model declarations as P30.14. Tests write only temporary synthetic data.

Call PlaceBrief.visit per bound run in episode order with the matching AST, resolved override,
validated hotspot bindings for this run, location classifier and first beat splitter.
Pass visits, declared places and actual available backdrops to PlaceBrief.write in a local
report directory. Art groups by place and distinct override asset. Base art and sound quote all visits
by place. Depth is requested only on the default image with a declared depth map.
Missing place images and missing overrides have separate counts. Both allow flat fallback.
Never package these reports. Production classification, release pipeline wiring and
verification against authored episodes remain pending.

Use the same asset inventory for binding and reporting. The local place-coverage.csv
counts all bound hotspot questions per place and the subset still awaiting art.
Two questions sharing one missing override count as two owed questions and one
placeholder override. Region count and label reuse do not change these totals.

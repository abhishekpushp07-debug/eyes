# P40.19 · Guidance report

From here with Kotlin 2.x and JDK 17+

```sh
set -eu
out=$(mktemp -d)
kotlinc ../P40.02/Interaction.kt ../P40.02/Skill.kt ../P40.03/SkillTable.kt \
  ../P40.08/ShapeHints.kt *.kt -d "$out/doctor.jar"
kotlin -classpath "$out/doctor.jar" studio.script.cli.DoctorGuidanceTestKt
```

Pass complete compiler roads and one evidence snapshot per source site.
The top-level and nested form sets must match the compiled interaction.
Use the bound, visible pool per place from P40.08. Supply held targets at that
instant, with stable IDs per form. Search counts only distinct indexed,
seen lines of the right form. Duplicate targets must agree on visibility and
indexing. Supply a fresh snapshot after reset. Different inventories on different roads
require separate snapshots and reports until an aggregation rule is chosen.

Join P40.17 shares() by episode and interaction mapped to compiler line.
Use lastSteps and visits from the same committed campaign snapshot. A decision
has no shape, no missing-hint warning and no rank. Scored written answers
can lack a hint but have no pointing pool. Unvisited pointing sites appear
separately. First-use and hint warnings include sites outside the top twenty.
Equal products sort by source location. Only structural facts are printed.

Synthetic projection only. Real CLI dispatch, source mapping, inventory
extraction, bound beginner campaign and mini JVM check remain open.

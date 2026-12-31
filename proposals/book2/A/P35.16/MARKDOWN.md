# P35.16 · Render the season campaign

Call `report.campaignSeasonMarkdown()` on the exact `SeasonCampaign.measure` return value in the simulator.
The result is the Markdown body for `docs/book2/campaign-season.md`. Use UTF-8 and preserve LF.
The function writes no file. Its warning is unconditional. A Report alone cannot authenticate a run.

Road fractions retain the full denominator, including roads with zero observations. The duration is in
nanoseconds. Each episode keeps its pack, total distinct carry count, up to twenty frequencies in the
reducer's order, and its own unreached branch IDs paired with conditions. `None` marks an empty list.
IDs and conditions are JSON strings in fenced text. This keeps repeated expressions, line breaks and
literal escape sequences distinct. Sort order uses the original keys before escaping.

## Focused JVM reproduction

Run in Bash at the repository root with this proposal present, Java 21 and LIB pointing to the approved
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```bash
set -euo pipefail
p=proposals/book2/A/P35.16/src
main=$p/main/kotlin/studio/sim
test=$p/test/kotlin/studio/sim
test "$(git hash-object "$main/SeasonCampaign.kt")" = 37af169882a77c82a4b868572b3cf00eba4df2ea
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
out=$(mktemp -d build/markdown.XXXXXXXX)
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$main/SeasonCampaign.kt" "$main/CampaignSeasonMarkdown.kt" \
  "$test/CampaignSeasonMarkdownTest.kt" -d "$out/suite.jar"
java -cp "$out/suite.jar:$cp" org.junit.runner.JUnitCore studio.sim.CampaignSeasonMarkdownTest
```

`multilineConditionCannotForgeHeading` supplies a single missed branch with a fence and heading in its
condition. Emitting LF literally breaks the one-line pair and invents a seventh episode heading.

All tests use synthetic observations and a controlled clock. Keep SIM and DOC open. Only after verifying
the bound packs, compiler inventory, policy execution, seed schedule, complete traces and CI timing can
the owner use actual results for the campaign document. Require 24,000 complete seasons with no faults,
dead ends or soft-locks and a duration below 120 seconds. Profile first if the run exceeds the budget.
Retain P35.03, P34.21, P11.05, P25.04, P25.25, approved P26.01, Book 1 GO and independent review.

# P40.03 · First use by source line and road

Run from this directory with Kotlin 2.x and JDK 17.

```sh
kotlinc ../P40.02/*.kt ../P40.08/*.kt *.kt -d /tmp/skills.jar
kotlin -classpath /tmp/skills.jar studio.script.compiler.report.SkillTableTestKt
```

Supply all feasible, complete roads in forward source order, one question per episode and line.
A branch can be empty. A site shared by several roads counts once in each of its skills and once
in its primary column. Every road means the earliest common source site for that skill.
First-use risks are checked separately on each road, including a later first meeting after a bypass.
Pass each advanced skill's prerequisites explicitly. A prerequisite met on the second use is on time.

Use Interaction(kind, options, staging) on the complete target trees before counting.
The same site on two roads must agree on nested forms too. A nested skill can satisfy
a prerequisite on that question. A bypass can make the shared compound site a first use.

Call `table.write(buildFolder, generatedWriterPath)` for skills.tsv and a Markdown checklist.
Each output replaces its own generated file. Keep written decisions separately.
The tests use only synthetic coordinates and options. They check both orders and every right index,
including a decision. Static counts are independent of player receipts and displayed hints.
Path enumeration, binding, prerequisite policy, writer review, real title results and gates are open.

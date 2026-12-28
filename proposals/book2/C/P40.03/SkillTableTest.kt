package studio.script.compiler.report

import java.nio.file.Files
import studio.script.compiler.hint.AnswerShape
import studio.script.compiler.hint.HintKind
import studio.script.compiler.hint.ShapeHint
import studio.script.compiler.hint.shapeHints
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage

fun main() {
    fun ask(episode: Int, line: Int, kind: Kind) = Question(Site(episode, line), Interaction(kind))
    val common = listOf(
        ask(1, 20, Kind.Reply), ask(1, 85, Kind.Clock),
        ask(1, 98, Kind.Proof), ask(1, 219, Kind.Compare)
    )
    val branch = ask(1, 232, Kind.Search)
    val end = listOf(ask(2, 81, Kind.Search), ask(3, 12, Kind.Cross))
    val roads = listOf(common + branch + end, common + end)
    val table = skillTable(3, roads, emptyMap())
    val expected = mapOf(
        Skill.Choose to Site(1, 20), Skill.Clock to Site(1, 85), Skill.Proof to Site(1, 98),
        Skill.Compare to Site(1, 219), Skill.Search to Site(1, 232), Skill.Cross to Site(3, 12)
    )
    check(table.rows.keys == Skill.entries.toSet() && table.warnings.isEmpty())
    check(table.rows.mapValues { it.value.first }.filterValues { it != null } == expected)
    val search = SkillRow(branch.site, end.first().site, listOf(1, 1, 0), listOf(1, 1, 0))
    check(table.rows.getValue(Skill.Search) == search)
    check(table.rows.getValue(Skill.Clock).uses == listOf(1, 0, 0))
    check(table.rows.getValue(Skill.Gather) == SkillRow(null, null, listOf(0, 0, 0), listOf(0, 0, 0)))
    check(skillTable(3, roads + listOf(emptyList<Question>()), emptyMap()).rows.values.all {
        it.everyRoad == null
    })

    val options = listOf(AnswerShape(Form.Pin), AnswerShape(Form.Pair))
    val staged = setOf(Stage.Deadline)
    val timed = Question(Site(1, 3), Interaction(Kind.Proof, options.map { it.form }.toSet(), staged))
    val plan = shapeHints(Kind.Proof, options, 1, staged)
    val timedTable = skillTable(1, listOf(listOf(timed)), emptyMap())
    check(plan.hint == ShapeHint(HintKind.Pair) && plan.primary == Skill.Compare)
    check(shapeHints(Kind.Proof, options, 0, staged).primary == plan.primary)
    check(shapeHints(Kind.Proof, options, null, staged).hint == null)
    check(timedTable.rows.filterValues { it.primary.single() == 1 }.keys == setOf(plan.primary))
    val exercised = setOf(Skill.Compare, Skill.Proof, Skill.Deadline)
    check(timedTable.rows.filterValues { it.uses.single() == 1 }.keys == exercised)
    check(Warning("TEACH_FIRST_USE_TIMED", Skill.Compare, timed.site) in timedTable.warnings)

    val base = ask(1, 1, Kind.Search)
    val first = ask(1, 2, Kind.Compare)
    val second = ask(1, 3, Kind.Compare)
    val late = ask(1, 4, Kind.Search).copy(once = true, realtime = true)
    val paths = listOf(listOf(base, first, second, late), listOf(first, second, late))
    val needs = mapOf(Skill.Compare to setOf(Skill.Search))
    val result = skillTable(1, paths, needs)
    check(result.warnings == listOf(
        Warning("TEACH_PREREQUISITE_LATE", Skill.Compare, second.site, Skill.Search),
        Warning("TEACH_FIRST_USE_ONCE", Skill.Search, late.site),
        Warning("TEACH_FIRST_USE_TIMED", Skill.Search, late.site)
    ))
    check(result == skillTable(1, paths.reversed() + paths, needs))
    check(skillTable(1, paths.take(1), needs).warnings.isEmpty())
    check(skillTable(1, listOf(listOf(base, first), listOf(second)), needs).warnings.isEmpty())
    check(skillTable(1, listOf(listOf(first, timed)), mapOf(Skill.Compare to setOf(Skill.Proof))).warnings.none {
        it.buildsOn == Skill.Proof
    })
    for (invalid in listOf(
        emptyList(), listOf(listOf(base, base)), listOf(listOf(first, base)), listOf(listOf(ask(2, 1, Kind.Cross))),
        listOf(listOf(base), listOf(base.copy(once = true)))
    )) {
        check(runCatching { skillTable(1, invalid, needs) }.exceptionOrNull() is IllegalArgumentException)
    }

    val root = Files.createTempDirectory("skills-test")
    try {
        val writer = root.resolve("writer/skills.md")
        val build = root.resolve("build")
        table.write(build, writer)
        check(Files.readAllLines(build.resolve("skills.tsv")).size == 18)
        check("Search\te1 L232\te2 L81\t1\t1\t1\t1\t0\t0" in Files.readString(build.resolve("skills.tsv")))
        result.write(build, writer)
        val report = Files.readString(writer)
        check(result.warnings.all { it.code in report })
        check("e1 L232" !in report)
    } finally {
        root.toFile().deleteRecursively()
    }
    println("P40.03 PASS 17 rows, 6 synthetic first sites, 3 warnings, 5 invalid inputs, primary/hint, TSV + Markdown")
}

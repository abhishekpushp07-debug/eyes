package studio.script.cli

import studio.script.compiler.hint.AnswerShape
import studio.script.compiler.hint.Place
import studio.script.compiler.hint.PlaceRef
import studio.script.compiler.report.Question
import studio.script.compiler.report.Site
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage

private fun nestedTargets() {
    val line = AnswerShape(Form.LogRow)
    val file = AnswerShape(Form.File)
    val pair = AnswerShape(Form.Pair, parts = listOf(line, file))
    val shapes = listOf(pair, line)
    val q = Question(Site(1, 2), Interaction(Kind.Proof, shapes))
    val data = GuidanceEvidence(shapes, 0, 0, listOf(HeldTarget(1, Form.Pair, true)), 1, 2)
    fun screen(row: GuidanceEvidence) =
        doctorGuidance(1, listOf(listOf(q)), emptyMap(), mapOf(q.site to row))
    check("e1 L2 | Compare | 1 | 1/2" in screen(data))
    for (changed in listOf(pair.copy(parts = listOf(line, AnswerShape(Form.ControlTarget))), AnswerShape(Form.Pair))) {
        val stale = data.copy(options = listOf(changed, line))
        check(runCatching { screen(stale) }.exceptionOrNull() is IllegalArgumentException)
    }
}

fun main() {
    nestedTargets()
    val search = Question(Site(1, 31), Interaction(Kind.Search, setOf(Form.LogRow)))
    val proof = Question(Site(1, 42), Interaction(Kind.Proof, setOf(Form.Pin, Form.Pair), setOf(Stage.Deadline)))
    val decision = search.copy(site = Site(1, 50))
    val unseen = search.copy(site = Site(1, 60))
    val others = List(20) { search.copy(site = Site(2, it + 1)) }
    val road = listOf(search, proof, decision, unseen) + others
    val held = List(9) { HeldTarget(it, Form.LogRow, seen = it != 7, indexed = it != 8) } +
        HeldTarget(0, Form.LogRow, true, true) + HeldTarget(9, Form.Pin, true, true)
    val logs = List(2) { AnswerShape(Form.LogRow) }
    val lines = GuidanceEvidence(logs, 0, 1, held, 3, 4)
    val narrow = Place(PlaceRef(202, 303), setOf(1, 2))
    val mixed = GuidanceEvidence(
        listOf(AnswerShape(Form.Pin), AnswerShape(Form.Pair, place = narrow)), 1, 0,
        List(6) { HeldTarget(it, Form.Pair, true) }, 2, 2
    )
    val evidence = others.associate { it.site to lines.copy(lastSteps = 5, visits = 10) } + mapOf(
        search.site to lines, proof.site to mixed, decision.site to lines.copy(rightIndex = null, lastSteps = 0),
        unseen.site to lines.copy(lastSteps = 0, visits = 0, writtenHints = 0)
    )
    fun report(data: Map<Site, GuidanceEvidence>) = doctorGuidance(2, listOf(road, road), emptyMap(), data)
    val screen = report(evidence)
    val ranked = screen.lines().filter { it.startsWith("e") }
    check(ranked.size == 20)
    check(ranked[0] == "e1 L42 | Compare | 6 | 2/2")
    check(ranked[1] == "e1 L31 | Search | 7 | 3/4")
    check(ranked.last() == "e2 L18 | Search | 7 | 5/10")
    check("e1 L50" !in screen && "202" !in screen && "303" !in screen)
    check("TEACH_FIRST_USE_TIMED | e1 L42 | Compare" in screen)
    check("No written hint | e1 L42, e1 L60\n" in screen)
    check("HINT_PLACE_TOO_NARROW | e1 L42\n" in screen && "Unvisited | e1 L60\n" in screen)
    val swapped = report(evidence + (proof.site to mixed.copy(rightIndex = 0)))
    check("HINT_PLACE_TOO_NARROW | \n" in swapped)
    check("e1 L42 | Compare | 0 | 2/2" in doctorGuidance(
        1, listOf(listOf(proof)), emptyMap(), mapOf(proof.site to mixed.copy(rightIndex = 0))
    ))
    for (bad in listOf(
        evidence - search.site,
        evidence + (search.site to lines.copy(lastSteps = 5)),
        evidence + (search.site to mixed),
        evidence + (search.site to lines.copy(held = held + held.first().copy(seen = false))),
        evidence + (search.site to lines.copy(held = listOf(held.first().copy(indexed = false)) + held)),
        evidence + (decision.site to lines.copy(rightIndex = null))
    )) check(runCatching { report(bad) }.exceptionOrNull() is IllegalArgumentException)
    val reset = report(evidence + (search.site to lines.copy(held = held.filter { it.id != 0 })))
    check("e1 L31 | Search | 6 | 3/4" in reset && report(evidence) == screen)
    println("P40.19 synthetic · 24 sites, top 20, 7 then 6 indexed seen, mixed primary + shape, 6 invalid joins + 2 stale nested forms")
}

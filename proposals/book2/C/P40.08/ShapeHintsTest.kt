package studio.script.compiler.hint

import studio.script.model.Skill
import studio.script.model.guidance.Interaction.Form
import studio.script.model.guidance.Interaction.Kind
import studio.script.model.guidance.Interaction.Stage

fun main() {
    val pin = PlaceRef(app = 1, container = 9)
    val puzzle = AnswerShape(Form.Hotspot, place = Place(pin, setOf(10, 11, 12)))
    fun spot(answer: AnswerShape, index: Int? = 0) =
        shapeHints(Kind.Proof, listOf(answer, AnswerShape(Form.Pin)), index, setOf(Stage.Loupe))

    val expected = HintPlan(Skill.Loupe, ShapeHint(HintKind.PictureSpot, place = pin))
    check(spot(puzzle) == expected)
    check(spot(puzzle.copy(place = Place(pin, setOf(40, 41, 42)))) == expected)
    for (ids in listOf(emptySet(), setOf(10), setOf(10, 10, 11))) {
        check(spot(puzzle.copy(place = Place(pin, ids))) ==
            HintPlan(Skill.Loupe, ShapeHint(HintKind.PictureSpot), HintWarning.HINT_PLACE_TOO_NARROW))
    }
    check(spot(puzzle, null) == HintPlan(Skill.Loupe, null))
    check(spot(puzzle, 1) == HintPlan(Skill.Loupe, ShapeHint(HintKind.Pin)))
    check(shapeHints(Kind.Action, listOf(puzzle), 0).hint == null)
    check(runCatching { spot(puzzle, 2) }.exceptionOrNull() is IllegalArgumentException)
    check(runCatching { spot(puzzle, -1) }.exceptionOrNull() is IllegalArgumentException)
    fun group(pool: Int, count: Int = 3): HintPlan {
        val option = AnswerShape(Form.SetOf, count, Place(pin, (1..pool).toSet()))
        return shapeHints(Kind.Action, listOf(option, AnswerShape(Form.Nothing)), 0)
    }
    for (size in 2..3) {
        check(group(size) == HintPlan(Skill.Gather, ShapeHint(HintKind.Group, 3), HintWarning.HINT_PLACE_TOO_NARROW))
    }
    check(group(4) == HintPlan(Skill.Gather, ShapeHint(HintKind.Group, 3, pin)))
    check(runCatching { group(4, 1) }.exceptionOrNull() is IllegalArgumentException)
    val ids = mutableSetOf(1, 2, 3, 4)
    val wide = Place(pin, ids)
    val leaf = AnswerShape(Form.Pin, place = wide)
    val pair = AnswerShape(Form.Pair, place = wide, parts = listOf(leaf, leaf))
    val members = MutableList(3) { leaf }
    val set = AnswerShape(Form.SetOf, place = wide, parts = members)
    val sequence = AnswerShape(Form.Sequence, place = wide, parts = List(4) { leaf })
    val foreign = leaf.copy(place = wide.copy(ref = PlaceRef(2, 9)))
    val mixed = set.copy(parts = listOf(leaf, leaf, pair.copy(parts = listOf(leaf, foreign))))
    val smaller = set.copy(parts = listOf(leaf, leaf, leaf.copy(place = Place(pin, setOf(1, 2, 3)))))
    val full = set.copy(parts = listOf(pair, pair))
    val spare = set.copy(parts = listOf(pair, leaf))
    ids.clear()
    members.clear()
    val choices = listOf(pair, set, sequence, mixed, smaller, full, spare)
    val dropped = HintPlan(Skill.Case, ShapeHint(HintKind.Group, 3), HintWarning.HINT_PLACE_TOO_NARROW)
    val hints = listOf(
        HintPlan(Skill.Case, ShapeHint(HintKind.Pair, place = pin)),
        HintPlan(Skill.Case, ShapeHint(HintKind.Group, 3, pin)),
        HintPlan(Skill.Case, ShapeHint(HintKind.Sequence), HintWarning.HINT_PLACE_TOO_NARROW),
        dropped, dropped,
        HintPlan(Skill.Case, ShapeHint(HintKind.Group, 2), HintWarning.HINT_PLACE_TOO_NARROW),
        HintPlan(Skill.Case, ShapeHint(HintKind.Group, 2, pin))
    )
    for (i in choices.indices) {
        check(shapeHints(Kind.Action, choices, i) == hints[i])
        check(shapeHints(Kind.Action, choices.reversed(), choices.lastIndex - i) == hints[i])
    }
    check(shapeHints(Kind.Action, choices, null) == HintPlan(Skill.Case, null))
    check(runCatching { set.copy(count = 2) }.exceptionOrNull() is IllegalArgumentException)
    check(runCatching { pair.copy(parts = listOf(leaf)) }.exceptionOrNull() is IllegalArgumentException)
    check(runCatching { leaf.copy(parts = listOf(pair)) }.exceptionOrNull() is IllegalArgumentException)
    println("P40.08 PASS 14 flat checks, 14 ordered compound hints, decision, 3 malformed trees")
}

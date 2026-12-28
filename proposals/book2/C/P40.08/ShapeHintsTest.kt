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
    println("P40.08 PASS 14 checks including 3-of-3 suppression, decisions, index bounds and primary stability")
}

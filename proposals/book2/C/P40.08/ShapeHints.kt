package studio.script.compiler.hint

import studio.script.model.Skill
import studio.script.model.of
import studio.script.model.guidance.Interaction
import studio.script.model.guidance.Interaction.Form

enum class HintKind {
    WrittenOption, WrittenLine, File, Pin, PictureSpot, Time, Pair, Words, Group, Details,
    Control, Sequence
}

data class PlaceRef(val app: Int, val container: Int)
data class ShapeHint(val kind: HintKind, val count: Int? = null, val place: PlaceRef? = null)
enum class HintWarning { HINT_PLACE_TOO_NARROW }
data class HintPlan(val primary: Skill, val hint: ShapeHint?, val warning: HintWarning? = null)

/** The compiler supplies distinct, reachable choices of the hinted kind in this container only. */
data class Place(val ref: PlaceRef, val candidates: Set<Int>)
data class AnswerShape(val form: Form, val count: Int? = null, val place: Place? = null)

/** A null index means every option is acceptable. The right shape always comes from this question. */
fun shapeHints(
    kind: Interaction.Kind,
    options: List<AnswerShape>,
    rightIndex: Int?,
    staging: Set<Interaction.Stage> = emptySet()
): HintPlan {
    require(options.isNotEmpty() && (rightIndex == null || rightIndex in options.indices))
    val forms = options.mapTo(mutableSetOf()) { it.form }
    val primary = Skill.of(Interaction(kind, forms, staging)).first()
    if (rightIndex == null || options.size == 1) return HintPlan(primary, null)
    val answer = options[rightIndex]
    require(if (answer.form == Form.SetOf) (answer.count ?: 0) >= 2 else answer.count == null)
    val hintKind = when (answer.form) {
        Form.Written, Form.Nothing -> HintKind.WrittenOption
        Form.Message, Form.Event, Form.LogRow, Form.DocumentLine -> HintKind.WrittenLine
        Form.File -> HintKind.File
        Form.Pin -> HintKind.Pin
        Form.Hotspot -> HintKind.PictureSpot
        Form.Time -> HintKind.Time
        Form.Pair -> HintKind.Pair
        Form.Phrase -> HintKind.Words
        Form.SetOf -> HintKind.Group
        Form.Details -> HintKind.Details
        Form.ControlTarget -> HintKind.Control
        Form.Sequence -> HintKind.Sequence
    }
    val place = answer.place
    // Suppress a container that would name the entire group, including the three-from-three case.
    val narrow = place != null && (place.candidates.size < 3 || place.candidates.size <= (answer.count ?: 0))
    return HintPlan(
        primary,
        ShapeHint(hintKind, answer.count, place?.ref?.takeUnless { narrow }),
        HintWarning.HINT_PLACE_TOO_NARROW.takeIf { narrow }
    )
}

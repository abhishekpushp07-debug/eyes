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
class AnswerShape(
    override val form: Form,
    val count: Int? = null,
    place: Place? = null,
    parts: List<AnswerShape> = emptyList()
) : Interaction.Target {
    override val parts = parts.toList()
    val place = place?.copy(candidates = place.candidates.toSet())
    val groupSize = if (form == Form.SetOf && parts.isNotEmpty()) parts.size else count
    // A nested pair can consume two candidates even though it counts as one set member.
    private val required: Int = if (parts.isEmpty()) {
        groupSize ?: if (form == Form.Pair) 2 else 1
    } else parts.fold(0) { total, part -> total + minOf(part.required, Int.MAX_VALUE - total) }

    // Only a pool certified for the entire tree may name a container.
    internal val shared: Place? = this.place?.takeIf { pool ->
        pool.candidates.size >= 3 && pool.candidates.size > required &&
            parts.all { it.shared == pool }
    }

    fun copy(
        form: Form = this.form,
        count: Int? = this.count,
        place: Place? = this.place,
        parts: List<AnswerShape> = this.parts
    ) = AnswerShape(form, count, place, parts)

    init {
        if (form == Form.SetOf) {
            require((groupSize ?: 0) >= 2 && (count == null || count == groupSize))
        } else {
            require(count == null)
            if (parts.isNotEmpty()) require(when (form) {
                Form.Pair -> parts.size == 2
                Form.Phrase, Form.Details -> parts.size == 1
                Form.Sequence -> true
                else -> false
            })
        }
    }
}

/** A null index means every option is acceptable. The right shape always comes from this question. */
fun shapeHints(
    kind: Interaction.Kind,
    options: List<AnswerShape>,
    rightIndex: Int?,
    staging: Set<Interaction.Stage> = emptySet()
): HintPlan {
    require(options.isNotEmpty() && (rightIndex == null || rightIndex in options.indices))
    val primary = Skill.of(Interaction(kind, options, staging)).first()
    if (rightIndex == null || options.size == 1) return HintPlan(primary, null)
    val answer = options[rightIndex]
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
    val narrow = answer.place != null && answer.shared == null
    return HintPlan(
        primary,
        ShapeHint(hintKind, answer.groupSize, answer.shared?.ref),
        HintWarning.HINT_PLACE_TOO_NARROW.takeIf { narrow }
    )
}

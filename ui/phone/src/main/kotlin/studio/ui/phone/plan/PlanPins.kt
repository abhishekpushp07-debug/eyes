package studio.ui.phone.plan

import androidx.compose.runtime.Immutable
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint

private const val FIRST_LETTER = 'A'

/** The three signs differ in shape, so that a plan can be read without colour. */
public sealed interface PlanSign {
    /** A numbered disc on something that can be touched. */
    public data class Thing(
        val number: Int,
    ) : PlanSign

    /** A lettered disc where one can stand. Its beak points where one looks. */
    public data class Stand(
        val letter: String,
        val facing: Int,
    ) : PlanSign

    /** A small cross where the tape holds. */
    public data object Tape : PlanSign
}

/** A name on the plan. [label] is what is said and written, [id] is what a touch gives. */
public data class PlanPin(
    val id: String,
    val label: String,
    val at: PlanPoint,
    val sign: PlanSign,
)

/** All signs of a plan. What is [chosen] has a ring, and the floor is lit around the stand he came [from]. */
@Immutable
public data class PlanPins(
    val all: List<PlanPin>,
    val chosen: Set<String> = emptySet(),
    val from: String? = null,
) {
    public companion object {
        public val None: PlanPins = PlanPins(emptyList())
    }
}

/** What stands on one floor. Numbers and letters count through the whole place, as they do in the model. */
public fun PlaceRef.pins(floor: String): List<PlanPin> {
    val standing =
        stands.mapIndexed { index, stand ->
            stand.eye to PlanSign.Stand("${FIRST_LETTER + index}", stand.facing).pin(stand.id, stand.label, stand.eye)
        }
    val touched =
        things.spots.mapIndexed { index, spot ->
            spot.at to
                PlanSign.Thing(index.inc()).pin(spot.id, spot.label, spot.at)
        }
    val taped = things.tape.map { it.at to PlanSign.Tape.pin(it.id, it.label, it.at) }
    return (standing + touched + taped).filter { (point) -> point.floor == floor }.map { (_, pin) -> pin }
}

private fun PlanSign.pin(
    id: String,
    label: String,
    point: RoomPoint,
): PlanPin = PlanPin(id, label, point.at, this)

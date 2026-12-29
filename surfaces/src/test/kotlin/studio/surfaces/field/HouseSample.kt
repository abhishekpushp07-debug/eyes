package studio.surfaces.field

import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Field
import studio.kernel.AssetId
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanArea
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall
import studio.script.model.story.calls
import studio.script.model.story.play

/** A printing shed between a lane and a yard, with three doors, and three units in front of it. */
@Suppress("MagicNumber") // The measures of a drawing.
internal object HouseSample {
    val brief =
        FieldBrief.Raid(
            plan = "shed",
            doors = mapOf("gate" to "front gate", "yard" to "yard door", "side" to "side door"),
            units =
                listOf(
                    FieldBrief.Unit("two", "Two", 2, mapOf("gate" to 1, "yard" to 4, "side" to 3)),
                    FieldBrief.Unit("four", "Four", 3, mapOf("gate" to 1, "side" to 2)),
                    FieldBrief.Unit("six", "Six", 1, mapOf("gate" to 2, "yard" to 6)),
                ),
        )

    /** The printer leaves in the third minute, looks for the side door first, and three hold him. */
    val scene =
        FieldScene(
            brief,
            FieldTruth.Raid(listOf(FieldTruth.Runner("the printer", 3, listOf("side", "yard"), 3))),
            listOf(
                RadioCall("reached.gate", line = "At the gate. All quiet."),
                RadioCall("open.side", "Desk", "Light at the side door! Somebody is out, and nobody stands there."),
                RadioCall("gone.yard", line = "We are at the yard. He is gone.", voice = AssetId("six-gone")),
                RadioCall("held.side", line = "Stop there! Put the bag down."),
                RadioCall("hurt.two", line = "He hit one of us."),
            ),
        )

    /** Nobody at the side door, and the yard is reached too late. */
    val late = orderOf("two" to "gate", "four" to "gate", "six" to "yard")
    val clean = orderOf("four" to "side")
    val costly = orderOf("two" to "side", "four" to "gate")

    fun run(order: Order): Field.Run {
        val steps = checkNotNull(scene.play(order)).steps
        val moments = steps.zip(scene.calls(steps)) { step, calls -> Field.Moment(step, calls.toPersistentList()) }
        return Field.Run(moments.toPersistentList(), over = true)
    }

    /** They are on their way, and this is the [minute] he sees. The last call that was [said] can still be heard. */
    fun sent(
        order: Order,
        minute: Int = 0,
        said: Int = 0,
    ) = RaidDraft(
        brief,
        order.moves.associate { it.what to it.at },
        RunClock(minute),
        Voices(said, heard = (said - 1).coerceAtLeast(0)),
    ).also { it.give() }

    private fun orderOf(vararg posts: Pair<String, String>) =
        Order(posts.map { (unit, door) -> Order.Move(door, unit) })

    private val corners = listOf(PlanPoint(300, 300), PlanPoint(1_000, 300), PlanPoint(1_000, 760), PlanPoint(300, 760))
    private val openings =
        listOf(
            listOf(PlanOpening("gate", OpeningKind.DOOR, "front gate", 260, 160)),
            listOf(PlanOpening("side", OpeningKind.DOOR, "side door", 200, 110)),
            listOf(PlanOpening("yard", OpeningKind.DOOR, "yard door", 380, 120)),
            listOf(PlanOpening("window", OpeningKind.WINDOW, "window", 150, 120)),
        )

    val plan =
        FloorPlan(
            "shed",
            PlanFrame(1_300, 1_000),
            corners.indices.map { PlanWall("wall$it", corners[it], corners[(it + 1) % corners.size], openings[it]) } +
                PlanWall("press", PlanPoint(650, 300), PlanPoint(650, 520)),
            listOf(
                PlanArea("floor", "Printing shed", corners),
                PlanArea(
                    "yard-ground",
                    "Yard",
                    listOf(PlanPoint(0, 780), PlanPoint(1_300, 780), PlanPoint(1_300, 1_000), PlanPoint(0, 1_000)),
                ),
            ),
        )

    fun unit(id: String): FieldBrief.Unit = brief.units.single { it.id == id }
}

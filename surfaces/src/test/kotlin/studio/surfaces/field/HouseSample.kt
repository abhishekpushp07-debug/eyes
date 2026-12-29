package studio.surfaces.field

import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanArea
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanOpening
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.PlanWall
import studio.script.model.story.FieldBrief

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

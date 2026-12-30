package studio.surfaces.field

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Field
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.MarkKind
import studio.script.model.scene.PlanArea
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanMark
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.play

/** Three corners of a quarter: through a crowd, across an empty bridge, along a wall. */
@Suppress("MagicNumber") // The measures of a drawing.
internal object StreetSample {
    private val brief =
        FieldBrief.Follow(
            plan = "quarter",
            corners =
                listOf(
                    FieldBrief.Corner(
                        "stall",
                        "The umbrella stops at the shoes. The street is full of people, and a boy calls out from the lamp maker's side.",
                        mapOf("lamps" to "Past the lamp maker", "cloth" to "Into the cloth market"),
                    ),
                    FieldBrief.Corner(
                        "bridge",
                        "Nobody else is out here. The umbrella is folded, and a coin is counted out for the ferry.",
                        mapOf("steps" to "Down the steps", "over" to "Over the bridge"),
                    ),
                    FieldBrief.Corner(
                        "well",
                        "A shed with one lamp. The key is already in the hand.",
                        mapOf("shed" to "To the shed", "wall" to "Along the wall"),
                    ),
                ),
        )

    /** Lost twice ends the walk, noticed twice spoils it. */
    val scene =
        FieldScene(
            brief,
            FieldTruth.Follow(
                listOf(
                    FieldTruth.Turn("lamps", crowded = true),
                    FieldTruth.Turn("steps", crowded = false, eyes = "the ferryman"),
                    FieldTruth.Turn("shed", crowded = false),
                ),
                sight = 2,
                patience = 2,
            ),
        )

    /** Lost at the first corner and noticed at the second. */
    val lost = Order(listOf(Order.Move("stall", "cloth.near"), Order.Move("bridge", "over.near")))

    private fun block(
        id: String,
        name: String,
        x: IntRange,
        y: IntRange,
    ) = PlanArea(
        id,
        name,
        listOf(
            PlanPoint(x.first, y.first),
            PlanPoint(x.last, y.first),
            PlanPoint(x.last, y.last),
            PlanPoint(x.first, y.last),
        ),
    )

    private fun mark(
        id: String,
        x: Int,
        y: Int,
    ) = PlanMark(id, MarkKind.PERSON, "", listOf(PlanPoint(x, y)))

    val plan =
        FloorPlan(
            "quarter",
            PlanFrame(4_000, 3_000),
            emptyList(),
            listOf(
                block("cloth", "Cloth market", 0..1_250, 0..1_050),
                block("lamps", "Lamp maker", 1_650..2_700, 0..1_050),
                block("school", "School", 0..1_250, 1_450..3_000),
                block("inn", "Inn", 1_650..2_700, 1_450..3_000),
                block("river", "Ferry", 3_250..4_000, 0..1_800),
                block("shed", "Printing shed", 3_100..4_000, 2_200..3_000),
            ),
            listOf(
                mark("stall", 1_450, 900),
                mark("stall.lamps", 1_950, 1_250),
                mark("stall.cloth", 700, 1_250),
                mark("bridge", 2_750, 1_250),
                mark("bridge.steps", 2_900, 1_750),
                mark("bridge.over", 3_600, 1_100),
                mark("well", 2_900, 2_100),
                mark("well.shed", 3_500, 2_250),
                mark("well.wall", 2_900, 2_800),
            ),
        )

    /** As the engine walks: the steps behind him, the corner where he stands, and nothing of the corners after it. */
    fun walk(vararg taken: String): Walk {
        val start =
            Field.View(
                brief.copy(corners = brief.corners.take(1)),
                Order(emptyList()),
                Field.Run(persistentListOf(), over = false),
            )
        return Walk(start, ::next).also { walk ->
            for (step in taken) {
                walk.take(step.substringBefore('.'))
                walk.keep(near = step.endsWith(FieldBrief.NEAR))
                walk.go()
            }
        }
    }

    fun next(
        view: Field.View,
        move: Order.Move,
    ): Field.View? {
        val walked = Order(view.order.moves + move)
        val gone = walked.moves.size
        if (view.run.over || move.at != (view.brief as FieldBrief.Follow).corners.last().at) return null
        val truth = scene.truth as FieldTruth.Follow
        val behind =
            scene.copy(
                brief.copy(corners = brief.corners.take(gone)),
                truth.copy(corners = truth.corners.take(gone)),
            )
        val steps = behind.play(walked)?.steps ?: return null
        val over = scene.play(walked) != null
        return Field.View(
            brief.copy(corners = brief.corners.take(if (over) gone else gone + 1)),
            walked,
            Field.Run(steps.map { Field.Moment(it, persistentListOf()) }.toPersistentList(), over),
        )
    }
}

package studio.script.compiler.film

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.model.nearestKey
import studio.script.model.scene.FloorPlan
import studio.script.model.story.PlaceRows
import studio.script.model.story.plans

/** The plan that a wall names, and the place of each of its cameras on it. */
internal class WallPlans(
    private val episode: LoweredEpisode,
) {
    fun problems(walls: Written<WallRows>): List<Problem> {
        val drawn = episode.pack.plans()
        val rows =
            episode.tables
                .of(PlaceRows.TABLE)
                ?.value
                ?.plan
                .orEmpty()
                .map { it.id }
        return walls.value.wall.flatMapIndexed { index, wall ->
            // A [[plan]] that cannot be drawn is told of at its own line.
            if (wall.plan in rows && wall.plan !in drawn) return@flatMapIndexed emptyList()
            val plan = drawn[wall.plan]
            val lost = "There is no [[plan]] '${wall.plan}' in this file".takeIf { wall.plan != null && plan == null }
            val marks = wall.cameras.map { camera -> camera.mark?.takeIf { lost == null }?.let { plan.lacks(it) } }
            val told = listOf("plan" to lost) + marks.mapIndexed { place, fault -> "cameras[$place].mark" to fault }
            told.mapNotNull { (key, fault) ->
                val at = walls.at("wall[$index].$key")
                fault?.let { invalid(at, "wall '${wall.id}': $it", ProblemCode.BIND_WALL_INVALID) }
            }
        }
    }

    private fun FloorPlan?.lacks(mark: String): String? {
        if (this == null) return "The mark '$mark' stands on no plan. Name the wall's plan too, or leave the mark out"
        val names = marks.map { it.id }
        if (mark in names) return null
        val near = nearestKey(mark, names)?.let { ". The nearest is '$it'" }.orEmpty()
        return "The plan '$id' has no mark '$mark'$near"
    }
}

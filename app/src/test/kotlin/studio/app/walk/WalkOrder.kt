package studio.app.walk

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import java.nio.file.Files
import java.nio.file.Path

/** What `tools/book3/walk.sh` asks for. The build hands it over in the environment. */
internal class WalkOrder(
    val title: TitleId,
    /** Null: the whole season. */
    val episode: Int?,
    /** Null: the fewest roads that take everything the episode has. */
    val roads: List<Road>?,
) {
    /** One walk from a new start. */
    internal class Walk(
        private val episode: Int?,
        private val road: Road,
    ) {
        fun plans(title: WalkTitle): List<WalkPlan> =
            if (episode == null) title.season(road) else listOf(title.evening(episode, road))

        override fun toString() = "${episode?.let { "episode $it" } ?: "season"}, $road"
    }

    fun walks(): List<Walk> {
        val known =
            roads ?: WalkTitle(title).cover(requireNotNull(episode) { "A cover needs the number of an episode" })
        return known.map { Walk(episode, it) }
    }

    internal companion object {
        val given: WalkOrder? = read(System.getenv())

        fun read(from: Map<String, String>): WalkOrder? {
            val title = from["STUDIO_WALK_TITLE"]?.ifBlank { null } ?: return null
            val roads = from["STUDIO_WALK_ROADS"].orEmpty().ifBlank { "best" }
            val known = if (roads == "cover") null else roads.split(',').map(::road)
            return WalkOrder(TitleId(title), from["STUDIO_WALK_EPISODE"]?.toIntOrNull(), known)
        }

        private fun road(name: String): Road =
            when {
                name == "best" -> Road.Best
                name == "wrong" -> Road.WrongFirst
                name.startsWith(SEED) -> Road.Seeded(name.removePrefix(SEED).toLong())
                name.startsWith(JOURNAL) -> journal(Path.of(name.removePrefix(JOURNAL)))
                else -> error("No road is called \"$name\": best, wrong, cover, seed=7 or journal=<file>")
            }

        /** One answer in each line, as the robot writes down a run that has failed. Its first line only says which run. */
        private fun journal(file: Path): Road {
            val answers = Files.readAllLines(file).filter { it.isNotBlank() && "\"earlier\"" !in it }
            return Road.Given(answers.map { Json.decodeFromString(Input.serializer(), it) }.toPersistentList())
        }

        private const val SEED = "seed="
        private const val JOURNAL = "journal="
    }
}

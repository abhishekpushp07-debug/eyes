package studio.script.model.story

import studio.kernel.AssetId
import studio.kernel.Outcome
import kotlin.math.abs

private const val FEWEST_FEEDS = 2
private const val MOST_FEEDS = 6
private const val SHORTEST_MS = 1L
private const val LONGEST_MS = 3_600_000L

/** Every reason why a wall cannot be shown as it stands, camera by camera. */
internal class WallFaults(
    private val wall: WallSpec,
    private val films: FilmTable,
) {
    fun all(): List<String> =
        buildList {
            if (AssetId.of(wall.id) is Outcome.Err) add("its id has to be a short name in small letters")
            if (wall.feeds.size !in FEWEST_FEEDS..MOST_FEEDS) add("a wall has two to six cameras")
            if (wall.span.lengthMs !in SHORTEST_MS..LONGEST_MS) add("a wall shows at most one hour")
            wall.feeds.repeated { it.id }.forEach { add("two cameras are called '$it'") }
            wall.feeds.repeated { it.label }.forEach { add("two cameras carry the name '$it'") }
            for (feed in wall.feeds) {
                (
                    camera(
                        feed,
                    ) + record(feed) + exits(feed)
                ).forEach { add("camera '${feed.id}': $it") }
            }
        }

    /** An error as long as the wall slides the whole record off the line, and nobody could ever find it. */
    private fun camera(feed: WallFeed): List<String> =
        listOfNotNull(
            "it has no name".takeIf { feed.id.isBlank() || feed.label.isBlank() },
            "its clock is further off than the wall is long".takeIf { abs(feed.camera.fastMs) >= wall.span.lengthMs },
        )

    private fun record(feed: WallFeed): List<String> {
        val (record, all) = feed.record to wall.recorded(feed)
        val missing = record.films.filter { length(it) == null }.map { "there is no film '${it.film}'" }
        val shown = record.films.mapNotNull { piece -> length(piece)?.let { piece.atMs until piece.atMs + it } }
        val busy = (shown + record.dark.map { it.fromMs until it.untilMs }).sortedBy { it.first }
        val outside = busy.any { it.isEmpty() || it.first !in all || it.last !in all }
        val doubled = busy.zipWithNext().any { (a, b) -> b.first <= a.last }
        return missing +
            listOfNotNull(
                "something lies outside what the camera recorded".takeIf { outside },
                "two films, or a film and a dark part, overlap".takeIf { doubled },
            )
    }

    private fun length(piece: FeedFilm): Long? = films[piece.film]?.size?.clock?.durationMs

    private fun exits(feed: WallFeed): List<String> =
        feed.exits.repeated { it.id }.map { "two ways out are called '$it'" } +
            feed.exits
                .filterNot {
                    it.leadsOn(
                        feed,
                    )
                }.map { "the way out '${it.id}' does not lead to two other cameras" } +
            feed.exits.filterNot { it.region.valid() }.map { "the way out '${it.id}' lies outside the picture" }

    private fun FeedExit.leadsOn(from: WallFeed): Boolean =
        to.toSet().size >= FEWEST_FEEDS && to.all { it != from.id && wall[it] != null }
}

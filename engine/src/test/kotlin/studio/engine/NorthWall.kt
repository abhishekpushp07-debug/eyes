package studio.engine

import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec

/** Three cameras over ten and a half minutes. The first has a film, and all of them are dark from minute 5 to 9. */
@Suppress("MagicNumber") // Minutes of the wall.
internal object NorthWall {
    val starts = StoryInstant(1_000)

    fun of(
        film: AssetId,
        item: Int,
    ): WallSpec {
        val feeds =
            listOf("a", "b", "c").map { id ->
                val films = if (id == "a") listOf(FeedFilm(film, 0)) else emptyList()
                val record = FeedRecord(films, listOf(DarkSpan(300_000, 540_000)))
                WallFeed(id, id.uppercase(), FeedCamera(AssetId("quiet")), record)
            }
        return WallSpec("north", item, WallSpan(starts, 630_000), feeds)
    }
}

package studio.script.model.story

import studio.kernel.AssetId

private const val START = 0L

/** What one camera shows at one millisecond. [Outside] is where its record has not begun or is over, which is not dark. */
public sealed interface FeedPicture {
    public data object Quiet : FeedPicture

    public data class Film(
        val film: AssetId,
        val frame: Int,
    ) : FeedPicture

    public data object Dark : FeedPicture

    public data object Outside : FeedPicture
}

/**
 * One line for every camera of a wall, from the first to the last millisecond of its span. A camera lies on it by the
 * time it prints, moved by what the player has set. For a place on the line: printed = place + shift, and true =
 * place + shift - fastMs. So a camera is set right when its shift is its error, and then the line is the true time.
 */
public class WallClock private constructor(
    public val wall: WallSpec,
    internal val films: FilmTable,
    private val shifts: Map<String, Long>,
) {
    public constructor(wall: WallSpec, films: FilmTable) : this(wall, films, emptyMap())

    public val places: LongRange = START until wall.span.lengthMs

    /** How far the camera has been set back. One whose error the story has told starts set right. */
    public fun shift(feed: WallFeed): Long = shifts[feed.id] ?: feed.camera.run { if (known) fastMs else START }

    /** The time the camera prints here, in milliseconds after the start of the wall. */
    public fun printed(
        feed: WallFeed,
        place: Long,
    ): Long = place + shift(feed)

    /** Never further than the whole wall: a lane that has left the line altogether shows nothing to line up. */
    public fun shifted(
        feed: WallFeed,
        ms: Long,
    ): WallClock {
        val most = places.last.coerceAtLeast(START)
        return WallClock(wall, films, shifts + (feed.id to ms.coerceIn(-most, most)))
    }

    /** The wall as it is once the player has found every error. */
    public fun right(): WallClock = WallClock(wall, films, wall.feeds.associate { it.id to it.camera.fastMs })

    public fun picture(
        feed: WallFeed,
        place: Long,
    ): FeedPicture {
        val time = printed(feed, place) - feed.camera.fastMs
        if (place !in places || time !in wall.recorded(feed)) return FeedPicture.Outside
        if (feed.record.dark.any { time >= it.fromMs && time < it.untilMs }) return FeedPicture.Dark
        for (piece in feed.record.films) {
            val clock = films[piece.film]?.size?.clock ?: continue
            val into = time - piece.atMs
            if (into in START until clock.durationMs) return FeedPicture.Film(piece.film, clock.frameAt(into))
        }
        return FeedPicture.Quiet
    }
}

/**
 * The true time a camera's record covers. It was cut by the clock that the camera prints, so a wrong clock covers other
 * minutes than its neighbours, and its lane looks like every other until somebody sets it right.
 */
internal fun WallSpec.recorded(feed: WallFeed): LongRange {
    val early = feed.camera.run { if (known) START else fastMs }
    return -early until span.lengthMs - early
}

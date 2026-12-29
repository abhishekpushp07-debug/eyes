package studio.script.model.story

private const val HALF = 2

/**
 * One line of the list that gives a film to somebody who cannot see or hear it: what is seen or heard in these frames,
 * by [who], and the [things] that can be pointed at meanwhile. It says what is there and never that it matters.
 */
public data class SpokenLine(
    val frames: IntRange,
    val text: String,
    val heard: Boolean = false,
    val who: String? = null,
    val things: List<FilmThing> = emptyList(),
) {
    /** The frame somebody means who points at this line. */
    val middle: Int get() = frames.first + (frames.last - frames.first) / HALF
}

/** What is seen and heard in the order it begins. */
public fun FilmDef.spoken(): List<SpokenLine> {
    val seen =
        words.seen.map { mark ->
            val line = SpokenLine(mark.from..mark.to, mark.text)
            line.copy(things = things.filter { thing -> line.frames.any { thing.at(it) != null } })
        }
    val heard = words.heard.map { SpokenLine(it.from..it.to, it.text, heard = true, who = it.who) }
    return (seen + heard).sortedBy { it.frames.first }
}

/** A stretch of one lane in the same list, in places on the line. */
public sealed interface SpokenPart {
    public val from: Long
    public val until: Long

    /** Without [lines] the film has no words yet. Each line stands at its own place. */
    public data class Film(
        override val from: Long,
        override val until: Long,
        val lines: List<Pair<Long, SpokenLine>>,
    ) : SpokenPart

    public data class Still(
        override val from: Long,
        override val until: Long,
        val picture: FeedPicture,
    ) : SpokenPart
}

/** Everything one camera has to say, from the first to the last minute of the wall and without a gap. */
public fun WallClock.spoken(feed: WallFeed): List<SpokenPart> =
    buildList {
        var place = places.first
        for (part in WallLanes(this@spoken)[feed]) {
            addAll(quiet(feed, place, part.from))
            val film = part.film?.let(films::get)
            add(
                if (film ==
                    null
                ) {
                    SpokenPart.Still(part.from, part.until, picture(feed, part.from))
                } else {
                    told(part, film)
                },
            )
            place = part.until
        }
        addAll(quiet(feed, place, places.last.inc()))
    }

/** A line that began before the lane's edge is still to be seen there, so it stands at the edge. */
private fun told(
    part: LanePart,
    film: FilmDef,
): SpokenPart {
    val clock = film.size.clock ?: return SpokenPart.Film(part.from, part.until, emptyList())
    val opens = part.from - part.cut
    val first = clock.frameAt(part.cut)
    val lines =
        film
            .spoken()
            .filter { it.frames.last >= first }
            .map { maxOf(part.from, opens + clock.millisAt(it.frames.first)) to it }
    return SpokenPart.Film(part.from, part.until, lines.filter { (at) -> at < part.until })
}

/** Nothing moves, or the record has not begun or is over. Never both in one stretch. */
private fun WallClock.quiet(
    feed: WallFeed,
    from: Long,
    until: Long,
): List<SpokenPart> {
    val record = wall.recorded(feed)
    val moved = feed.camera.fastMs - shift(feed)
    val starts = (record.first + moved).coerceIn(from, until)
    val ends = (record.last.inc() + moved).coerceIn(starts, until)
    return listOf(
        SpokenPart.Still(from, starts, FeedPicture.Outside),
        SpokenPart.Still(starts, ends, FeedPicture.Quiet),
        SpokenPart.Still(ends, until, FeedPicture.Outside),
    ).filter { it.from < it.until }
}

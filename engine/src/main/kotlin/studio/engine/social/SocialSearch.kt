package studio.engine.social

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.search.Location
import studio.engine.search.Query
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchIndex
import studio.engine.search.query
import studio.engine.search.shownText
import studio.engine.social.Social.Feed
import studio.engine.social.Social.PostView
import studio.engine.social.Social.Thing
import studio.engine.world.PlayerPin
import studio.script.model.Cast

/**
 * Finds posts, stories and comments of one feed by what they say, by who wrote them and by the words of a reel. What the player
 * kept is found by the words he took. What says nothing any more is not in here at all. Build it once for a feed, away from the screen.
 */
public class SocialSearch internal constructor(
    feed: Feed,
    cast: Cast,
) {
    // One wording of a line is one thing, wherever it stands.
    private val things: Map<PlayerPin, Thing> =
        (feed.kept + feed.entries.filterIsInstance<PostView>() + feed.stories)
            .flatMap { it.comments + it }
            .filter { it.line.body != null }
            .associateBy { it.line.keep }

    private val index =
        SearchIndex.rebuild(
            things.entries.asSequence().flatMap { (place, thing) ->
                thing.texts(cast).map { (field, text) ->
                    val where = Location(place, place.seq.toLong(), field)
                    SearchEntry(where, thing.line.at, thing.line.from) to text
                }
            },
        )

    /** The best first, then the newest. [Feed.at] leads from a comment to what it stands under. */
    public fun find(text: String): PersistentList<Thing> =
        index
            .query(Query(text))
            .map { it.entry.location.context }
            .distinct()
            .map(things::getValue)
            .toPersistentList()
}

private fun Thing.texts(cast: Cast): List<Pair<SearchField, String>> =
    listOfNotNull(
        line.body?.let { SearchField.CAPTION to it.shownText() },
        cast.contacts.find { it.id == line.from }?.let { SearchField.WRITER to it.name },
        (this as? PostView)?.reel?.let { SearchField.TRANSCRIPT to it.words },
    )

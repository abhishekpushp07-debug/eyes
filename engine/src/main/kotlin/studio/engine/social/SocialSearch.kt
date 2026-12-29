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
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind

/**
 * Finds posts, stories and comments of one feed by what they say, by who wrote them and by the words of a reel. What the player
 * kept is found by the words he took. What says nothing any more is not in here at all.
 */
internal class SocialSearch(
    feed: Feed,
    cast: Cast,
) : Social.Search {
    // One wording of a line is one thing, wherever it stands.
    private val things: Map<PlayerPin, Thing> = feed.things().associateBy { it.line.keep }

    private val index =
        SearchIndex.rebuild(
            things.entries.asSequence().flatMap { (place, thing) ->
                thing.texts(cast).map { (field, text) ->
                    val where = Location(place, place.seq.toLong(), field)
                    SearchEntry(where, thing.line.at, thing.line.from) to text
                }
            },
        )

    override fun find(text: String): PersistentList<Thing> =
        index
            .query(Query(text))
            .map { it.entry.location.context }
            .distinct()
            .map(things::getValue)
            .toPersistentList()
}

/** Whoever is only a masked number here is not found by its digits. */
private fun Cast.name(who: ContactId): String? =
    contacts.find { it.id == who }?.takeIf { it.kind != ContactKind.UNKNOWN_NUMBER }?.name

private fun Thing.texts(cast: Cast): List<Pair<SearchField, String>> =
    listOfNotNull(
        line.body?.let { SearchField.CAPTION to it.shownText() },
        cast.name(line.from)?.let { SearchField.WRITER to it },
        (this as? PostView)?.reel?.let { SearchField.TRANSCRIPT to it.words },
    )

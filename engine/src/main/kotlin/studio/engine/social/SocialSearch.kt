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
            things.entries.asSequence().map { (place, thing) ->
                val where = Location(place, place.seq.toLong(), SearchField.CAPTION)
                SearchEntry(where, thing.line.at, thing.line.from) to thing.text(cast)
            },
        )

    override fun find(text: String): PersistentList<Thing> {
        val found = index.query(Query(text)).mapTo(HashSet()) { it.entry.location.context }
        return things.filterKeys(found::contains).values.toPersistentList()
    }
}

/** Whoever is only a masked number here is not found by its digits. */
private fun Cast.name(who: ContactId): String? =
    contacts.find { it.id == who }?.takeIf { it.kind != ContactKind.UNKNOWN_NUMBER }?.name

/** One text, so that a name and a word of the same post are found together. */
private fun Thing.text(cast: Cast): String =
    listOfNotNull(cast.name(line.from), line.body?.shownText(), (this as? PostView)?.reel?.words).joinToString("\n")

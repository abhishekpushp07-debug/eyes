package studio.script.compiler.book

import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.Slug
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Lane
import studio.script.model.story.Way

/** Who and where the book may speak of: the cast and the scenes, and what the book itself adds to them. */
internal class BookNames(
    page: BookPage,
    source: TitleSource,
    trees: List<SeasonTree>,
) {
    private val cast = source.cast
    private val names = PlaceNames().apply { scenes(source, trees) }
    private val visited = names.all.keys.toMutableSet()

    /** The cast in its own order, then the phones and cars of the book. */
    val lanes: List<Lane> = cast.contacts.map { Lane(LaneId(it.id.value), it.id) } + things(page)
    private val measured = roads(page)
    val ways: List<Way> = measured.map { it.second }
    val places: Map<PlaceId, String> get() = names.all

    /** A phone is not the hand that held it. Only a thing can be the owner of a call record. */
    fun thing(id: LaneId): Boolean = lanes.any { it.id == id && it.contact == null }

    /** Whether the player reads the messages of [sender] there without a name, as the phone decides it. */
    fun hides(
        source: Target,
        sender: ContactId,
    ): Boolean {
        val thread = (source as? Target.Message)?.thread
        return cast.threads.any { it.id == thread && it.kind == ThreadKind.UNKNOWN_NUMBER } ||
            cast.contacts.any { it.id == sender && it.kind == ContactKind.UNKNOWN_NUMBER }
    }

    fun lane(
        row: BookRow,
        key: String,
    ): LaneId? {
        val who = row.text(key, lanes.first().id.value) ?: return null
        return lanes.find { it.id.value == who }?.id
            ?: row.say(
                key,
                "Nobody is called \"$who\". Write one of ${lanes.joinToString { it.id.value }}, or add a [[lane]]",
            )
    }

    /** Somebody of the cast. A thing has no number in a phone. */
    fun contact(
        row: BookRow,
        key: String,
    ): LaneId? {
        val who =
            row.text(
                key,
                cast.contacts
                    .first()
                    .id.value,
            ) ?: return null
        val known = cast.contacts.map { it.id.value }
        return if (who in
            known
        ) {
            LaneId(who)
        } else {
            row.say(key, "The cast has no \"$who\". Write one of ${known.joinToString()}")
        }
    }

    fun place(
        row: BookRow,
        key: String,
    ): PlaceId? {
        val written = row.textOrNull(key, places.values.firstOrNull().orEmpty()) ?: return null
        val place = PlaceId(Slug.of(written))
        if (place !in places) {
            return row.say(
                key,
                "No scene is at \"$written\". Write one of ${places.values.joinToString()}, " +
                    "or add a [[road]] that says how far it is from one of them",
            )
        }
        // Even under a name that is taken: one slip is told once.
        visited.add(place)
        return named(row, key, written)
    }

    /** A road to a place where nobody ever is has a slip in its name, and would never be used. */
    fun checkRoads() {
        val known = places.filterKeys { it in visited }.values.joinToString()
        for ((row, way) in measured) {
            for ((end, place) in listOf(FROM to way.from, TO to way.to)) {
                if (place !in visited) row.say(end, "Nobody is ever at ${places[place]}. Scenes and facts know $known")
            }
        }
    }

    private fun named(
        row: BookRow,
        key: String,
        place: String,
    ): PlaceId? = names.add(place, row.ref(key)) { row.say(key, it) }

    private fun things(page: BookPage): List<Lane> {
        val taken = cast.contacts.mapTo(mutableSetOf()) { it.id.value }
        val called = cast.contacts.mapTo(mutableSetOf()) { it.name.lowercase() }
        return page.top.rows("lane", setOf("id", "name")).mapNotNull { row ->
            val id = row.text("id", "red-phone")
            val name = row.text("name", "The red phone")
            when {
                id == null || name == null -> null

                !taken.add(
                    id,
                ) -> row.say("id", "\"$id\" is taken already, in the cast or above. Give this one its own id")

                !called.add(
                    name.lowercase(),
                ) -> row.say("name", "\"$name\" is taken already. Two lines of one name look like one")

                else -> Lane(LaneId(id), name = name)
            }
        }
    }

    private fun roads(page: BookPage): List<Pair<BookRow, Way>> {
        val known = mutableSetOf<Set<PlaceId>>()
        return page.top.rows("road", ROAD_KEYS).mapNotNull { row ->
            // A road that is wrong still names its two ends, so that one slip is told once.
            val from = row.text(FROM, "Place")?.let { end -> named(row, FROM, end) }
            val to = row.text(TO, "Other place")?.let { end -> named(row, TO, end) }
            val minutes = row.minutes("minutes", NONE, TWO_DAYS)
            if (from == null || to == null || minutes == null) return@mapNotNull null
            val way = Way(from, to, minutes)
            when {
                way.from == way.to -> {
                    row.say(
                        TO,
                        "A road leads somewhere else. ${places[from]} and ${places[to]} are one place already",
                    )
                }

                !known.add(
                    setOf(way.from, way.to),
                ) -> {
                    row.say(FROM, "This road stands above already. Keep one of the two")
                }

                else -> {
                    row to way
                }
            }
        }
    }

    private companion object {
        const val NONE = 0

        /** The line shows one night at a time, and two nights lie further apart than this. */
        const val TWO_DAYS = 2_880
        const val FROM = "from"
        const val TO = "to"
        val ROAD_KEYS = setOf(FROM, TO, "minutes")
    }
}

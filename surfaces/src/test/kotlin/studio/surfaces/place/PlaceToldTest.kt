package studio.surfaces.place

import org.junit.Test
import studio.script.model.Words
import studio.script.model.ir.ImageRegion
import studio.script.model.scene.around
import studio.script.model.words.P68Words
import studio.surfaces.StoreRoomPlace
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the list of a place says, worked out without a page. How it is read and pressed stands in [PlaceA11yTest]. */
@Suppress("MagicNumber") // Degrees and shares of a picture.
internal class PlaceToldTest {
    private val place = StoreRoomPlace.named
    private val words = Words.of("en")
    private val stands = place.stands.associateBy { it.id }
    private val names = (place.things.spots.map { it.id } + place.things.tape.map { it.id }).toSet()
    private val sides = listOf("Ahead", "Right", "Behind you", "Left")

    private fun open(stand: String = "a"): OpenPlace {
        val bare = PlaceSession(place).open(PlaceMeans(model = false, rounds = false))
        return OpenPlace(place, null, bare).apply { touch(listOf(stand)) }
    }

    @Test
    fun inTheRoomItNamesOnlyWhatAPictureOfTheStandShows() {
        for ((id, stand) in stands) {
            val open = open(stand = id)
            val things = place.told(open.state, words).map { it.id }
            open.measure(true)
            val points = place.told(open.state, words).map { it.id }
            assertEquals(place.around(stand).map { it.id }.toSet(), (things + points).toSet())
            assertEquals(
                place.things.spots
                    .map { it.id }
                    .filter { it in things }
                    .toSet(),
                things.toSet(),
            )
        }
    }

    /** The baked strip knows nothing of the rule: its middle is where he looks, and its width is a whole turn. */
    @Test
    fun theDirectionsAreThoseOfTheBakedPictures() {
        val seen = mutableSetOf<String>()
        for ((id, stand) in stands) {
            val open = open(stand = id)
            val told = place.told(open.state, words) + place.told(open.apply { measure(true) }.state, words)
            for (region in checkNotNull(checkNotNull(stand.pictures).round).regions.filter { it.id in names }) {
                val turned = (region.middle() - 0.5) * 360 + 45
                val side = sides[(turned.mod(360.0) / 90).toInt()]
                val said = told.single { it.id == region.id }.words
                // Close to a border the middle of a thing may lie on the other side of it than its point.
                if (turned.mod(90.0) !in 8.0..82.0 || sides.none(said::startsWith)) continue
                assertTrue(said.startsWith(side), "'$said' from $id, and the picture says $side")
                seen += "$id $side"
            }
        }
        assertEquals(sides.toSet(), seen.mapTo(mutableSetOf()) { it.substringAfter(' ') })
        assertEquals(stands.keys, seen.mapTo(mutableSetOf()) { it.substringBefore(' ') })
    }

    private fun ImageRegion.middle(): Double {
        val across = if (shape == "poly") coords.filterIndexed { index, _ -> index % 2 == 0 } else null
        return across?.let { (it.min() + it.max()) / 2 }
            ?: if (shape == "rect") coords[0] + coords[2] / 2 else coords[0]
    }

    /** Worked out by hand from the plan of the store room. */
    @Test
    fun whatIsToldFromEveryStandAndFromOutside() {
        val ground =
            listOf("1, Clean square in the dust", "2, Crate", "3, Book on a stool", "4, Lamp", "5, Ladder")
                .map { "Ground floor: $it" }
        val told =
            mapOf(
                "a" to
                    listOf(
                        "Ahead, low: 1, Clean square in the dust",
                        "Right, low, near: 2, Crate",
                        "Right: 5, Ladder",
                        "Right: 4, Lamp",
                    ),
                "b" to
                    listOf(
                        "Ahead: 5, Ladder",
                        "Ahead, low: 2, Crate",
                        "Ahead: 4, Lamp",
                        "Left, low: 1, Clean square in the dust",
                    ),
                "c" to
                    listOf(
                        "Ahead, low: 1, Clean square in the dust",
                        "Ahead, low: 3, Book on a stool",
                        "Left, near: 5, Ladder",
                        "Left: 4, Lamp",
                        "Left, low: 2, Crate",
                    ),
                "d" to listOf("Ahead, low: 6, Hatch", "Ahead, low: 7, Trunk"),
                "ground" to ground,
                "loft" to ground + listOf("Loft: 6, Hatch", "Loft: 7, Trunk"),
            )
        for ((from, rows) in told) {
            val open = if (from in stands) open(stand = from) else open()
            if (from !in stands) open.state = open.state.copy(at = Whereabouts(Showing.PLAN, "a", from))
            assertEquals(rows, place.told(open.state, words).map { it.words }, from)
        }
    }

    @Test
    fun everyWordOfThePlaceIsThereInThreeLanguages() {
        val keys = P68Words::class.java.fields.mapNotNull { it.get(null) as? String }
        val texts = listOf("hi-Latn", "hi", "en").map { tag -> Words.of(tag).snapshot().filterKeys(keys::contains) }
        for (text in texts) assertEquals(emptySet(), keys.toSet() - text.keys)
        val (hinglish, hindi, english) = texts
        assertEquals(emptyList(), keys.filter { hindi[it] == english[it] || hindi[it] == hinglish[it] })
        // Two words are the same in both.
        assertEquals(setOf(P68Words.LENGTH, P68Words.MODEL), keys.filter { hinglish[it] == english[it] }.toSet())
    }

    @Test
    fun itSpeaksInTheLanguageOfTheGame() {
        val state = open(stand = "c").state
        val said =
            listOf("en", "hi-Latn", "hi").map {
                place
                    .told(state, Words.of(it))
                    .first { row ->
                        row.id == "square"
                    }.words
            }
        val name = "1, Clean square in the dust"
        assertEquals(listOf("Ahead, low: $name", "Saamne, neeche: $name", "सामने, नीचे: $name"), said)
    }
}

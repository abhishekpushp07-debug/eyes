package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonFacts
import studio.engine.world.Stats
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The shape that stands in the save. Its content is tested by SeasonFactsTest. */
internal class SeasonFactsShapeTest {
    private val finished = EpisodeResult(Carry(), Stats())

    @Test
    fun aGroupThatEverybodyLeftIsKeptAndComesBackAsItWas() {
        val facts =
            SeasonFacts(
                persistentMapOf(group to persistentListOf(second, first), empty to persistentListOf()),
                persistentMapOf(first to "On the road"),
                persistentMapOf(second to "The man with the boat"),
                persistentSetOf(group, empty),
            )
        val text = written(finished.copy(carry = Carry(facts = facts)))
        val back = Json.decodeFromString<EpisodeResult>(text).carry.facts
        assertEquals(facts, back)
        assertEquals(listOf(second, first), back?.members?.get(group)?.toList())
    }

    @Test
    fun anEveningWithoutFactsTakesNoRoomAndOpensAsBefore() {
        val text = written(finished)
        assertFalse("facts" in text, text)
        assertNull(Json.decodeFromString<EpisodeResult>(text).carry.facts)
    }

    @Test
    fun aNameThatIsNoNameIsRefused() {
        assertFailsWith<SerializationException> { Json.decodeFromString<SeasonFacts>("""{"threads":["a b"]}""") }
    }

    /** As the save writes it, with everything that has a default. */
    private fun written(result: EpisodeResult) =
        CanonicalJson.encode(EpisodeResult.serializer(), result).decodeToString()

    private companion object {
        val first = ContactId("first")
        val second = ContactId("second")
        val group = ThreadId("group")
        val empty = ThreadId("empty")
    }
}

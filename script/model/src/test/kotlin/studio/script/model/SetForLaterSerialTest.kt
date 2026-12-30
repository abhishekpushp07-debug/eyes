package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SayMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class SetForLaterSerialTest {
    @Test
    fun theSettingTimeRoundTripsAndALineWithoutItIsWrittenAsBefore() {
        val later = SayMeta(setAt = StoryInstant(SET))
        assertTrue(later.sendsItself)
        assertFalse(SayMeta().sendsItself)
        assertEquals("""{"delayedStoryMinutes":null,"forwarded":false}""", written(SayMeta()))
        assertEquals(later, Json.decodeFromString(SayMeta.serializer(), written(later)))
    }

    /** A reader that does not know it would send the message at once, and nobody would hear of it. */
    @Test
    fun aPackWithAMessageSetForLaterAsksForAReaderThatWaits() {
        val said = Op.Say(ContactId("ann"), Body.Text("Home by ten"))
        val plain = pack(said)
        assertEquals(0, plain.formatMinor)
        assertFalse("formatMinor" in plain.encode().decodeToString())
        val later = pack(said, said.copy(meta = SayMeta(setAt = StoryInstant(SET))))
        assertEquals(2, later.formatMinor)
        assertEquals(2, later.withTables(emptyMap()).formatMinor)
        assertEquals(later, EpisodePack.decode(later.encode()).getOrNull())
        val silent = later.encode().decodeToString().replace("\"formatMinor\":2", "\"formatMinor\":1")
        assertIs<Outcome.Err>(EpisodePack.decode(silent.encodeToByteArray()))
    }

    private fun pack(vararg ops: Op) =
        EpisodePack(PackHeader(TitleId("sample"), SeasonId("s1"), 1, "", StoryDate(2028, 1, 1), ""), ops.toList())

    private fun written(meta: SayMeta) = CanonicalJson.encode(SayMeta.serializer(), meta).decodeToString()

    private companion object {
        const val SET = 850L
    }
}

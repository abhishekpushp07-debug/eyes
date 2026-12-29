package studio.script.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AppId
import studio.kernel.SeasonId
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class StreamsModelTest {
    private fun at(pc: Int) = StoryLine(SeasonId("winter"), 1, pc)

    @Test
    fun aBroadcastComesBackEqualAndItsEffectsHaveTheNamesAWriterTypes() {
        val shown = StreamEffect.entries.mapIndexed { index, effect -> StreamCue(at(index + 3), effect) }
        val table = StreamTable(listOf(StreamDef(AppId("pond"), at(1), listOf(at(2), at(4)), shown, at(9))))
        val raw = StreamTable.TABLE.encode(table)
        assertEquals(table, StreamTable.TABLE.decode(raw))
        for (name in listOf("lights-down", "white-out", "cut")) assertTrue("\"$name\"" in raw.toString())
        assertNull(StreamTable.TABLE.decode(JsonObject(mapOf("stream" to JsonPrimitive(1)))))
    }
}

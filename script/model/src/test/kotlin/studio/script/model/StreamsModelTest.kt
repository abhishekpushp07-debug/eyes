package studio.script.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class StreamsModelTest {
    private fun JsonObject.rows() = getValue("stream").jsonArray.map { it.jsonObject }

    private fun at(pc: Int) = StoryLine(SeasonId("winter"), 1, pc)

    @Test
    fun aBroadcastComesBackEqualAndItsEffectsHaveTheNamesAWriterTypes() {
        val shown = StreamEffect.entries.mapIndexed { index, effect -> StreamCue(at(index + 3), effect) }
        val counts = listOf(StreamCount(at(1), viewers = 12), StreamCount(at(2), 2, reactions = "🎈"))
        val told = listOf(at(2), at(4))
        val room = StreamDef(AppId("pond"), at(1), told, shown, at(9), counts, "ice", AssetId("window"))
        val table = StreamTable(listOf(room))
        val raw = StreamTable.TABLE.encode(table)
        assertEquals(table, StreamTable.TABLE.decode(raw))
        for (name in listOf("lights-down", "white-out", "cut")) assertTrue("\"$name\"" in raw.toString())
        assertFailsWith<IllegalArgumentException> { StreamCount(at(1), viewers = -1) }
        val before = StreamTable(listOf(StreamDef(AppId("pond"), at(1))))
        assertEquals(
            setOf("app", "open"),
            StreamTable.TABLE
                .encode(before)
                .rows()
                .single()
                .keys,
            "as in a pack of before",
        )
        assertNull(StreamTable.TABLE.decode(JsonObject(mapOf("stream" to JsonPrimitive(1)))))
    }
}

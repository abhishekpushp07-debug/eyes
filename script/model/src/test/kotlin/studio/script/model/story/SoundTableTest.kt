package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.ir.LogRowTarget
import kotlin.test.assertEquals

@Suppress("MagicNumber")
class SoundTableTest {
    private val hour = SoundHour("gong", "The gong on the board", StoryClock(972), LogRowTarget(AssetId("board"), 3))

    private fun bench(note: String) =
        SoundBench(
            AssetId(note),
            AssetId("$note-layers"),
            20_000,
            listOf(SoundLayer(LayerKind.VOICE, 0, 0, AssetId("$note-voice"))),
            listOf(SoundMark("word", 0, 900, "Somebody clears the throat", 0)),
        )

    private fun read(table: JsonObject) = SoundTable.of(mapOf(SoundTable.NAME to table))

    @Test
    fun benchesAndHoursComeBackAsTheyWentIn() {
        val table = SoundTable(listOf(bench("one"), bench("two")), listOf(hour))
        val packed = Json.encodeToString(JsonObject.serializer(), table.encode())
        val read = read(Json.decodeFromString(JsonObject.serializer(), packed))
        assertEquals(table.benches, read.benches)
        assertEquals(table.hours, read.hours)
    }

    @Test
    fun oneDamagedEntryNeverTakesTheOthersWithIt() {
        val good = SoundTable(listOf(bench("one"), bench("two"), bench("three")), listOf(hour)).encode()
        val rows = good.getValue("benches").jsonArray
        val broken =
            listOf(
                JsonPrimitive("bench"),
                JsonObject(emptyMap()),
                JsonObject((rows[1] as JsonObject) + ("lengthMs" to JsonPrimitive(-5))),
                JsonObject((rows[1] as JsonObject) + ("lengthMs" to JsonPrimitive("long"))),
                rows[0],
            )
        broken.forEach { damage ->
            val table = JsonObject(good + ("benches" to JsonArray(listOf(rows[0], damage, rows[2]))))
            assertEquals(listOf("one", "three"), read(table).benches.map { it.note.value }, "$damage")
            assertEquals(listOf(hour), read(table).hours)
        }
    }

    @Test
    fun anEpisodeWithoutSoundHasAnEmptyTable() {
        val shapes =
            listOf(
                emptyMap(),
                mapOf("other" to SoundTable(listOf(bench("one")), listOf(hour)).encode()),
                mapOf(SoundTable.NAME to JsonObject(emptyMap())),
                mapOf(
                    SoundTable.NAME to
                        JsonObject(mapOf("benches" to JsonPrimitive(1), "hours" to JsonObject(emptyMap()))),
                ),
            )
        shapes.forEach { tables ->
            assertEquals(0, SoundTable.of(tables).benches.size + SoundTable.of(tables).hours.size)
        }
    }
}

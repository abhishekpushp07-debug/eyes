package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.PackHeader
import kotlin.test.assertEquals

@Suppress("MagicNumber")
class SoundTableTest {
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "", StoryDate(2026, 1, 1), "")
    private val plain = EpisodePack(header, emptyList())
    private val hour = SoundHour("gong", "The gong on the board", StoryClock(972), LogRowTarget(AssetId("board"), 3))

    private fun bench(note: String) =
        SoundBench(
            AssetId(note),
            AssetId("$note-layers"),
            20_000,
            listOf(SoundLayer(LayerKind.VOICE, 0, 0, AssetId("$note-voice"))),
            listOf(SoundMark("word", 0, 900, "Somebody clears the throat", 0)),
        )

    private fun pack(tables: Map<String, JsonObject>) = SoundTable.of(plain.withTables(emptyMap(), tables))

    private fun read(table: JsonObject) = pack(mapOf(SoundTable.TABLE.name to table))

    @Test
    fun benchesAndHoursComeBackAsTheyWentIn() {
        val table = SoundTable(listOf(bench("one"), bench("two")), listOf(hour))
        val packed = Json.encodeToString(JsonObject.serializer(), SoundTable.TABLE.encode(table))
        assertEquals("sound", SoundTable.TABLE.name, "A pack that is out there holds it under this name")
        assertEquals(table, read(Json.decodeFromString(JsonObject.serializer(), packed)))
    }

    @Test
    fun twoHoursMayBearTheSameWordsButNotTheSameName() {
        val again = hour.copy(id = "second")
        val table = SoundTable(emptyList(), listOf(hour, again, hour.copy(text = "Twice")))
        assertEquals(listOf(hour, again), read(SoundTable.TABLE.encode(table)).hours)
    }

    @Test
    fun oneDamagedEntryNeverTakesTheOthersWithIt() {
        val good = SoundTable.TABLE.encode(SoundTable(listOf(bench("one"), bench("two"), bench("three")), listOf(hour)))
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
                mapOf("other" to SoundTable.TABLE.encode(SoundTable(listOf(bench("one")), listOf(hour)))),
                mapOf(SoundTable.TABLE.name to JsonObject(emptyMap())),
                mapOf(
                    SoundTable.TABLE.name to
                        JsonObject(mapOf("benches" to JsonPrimitive(1), "hours" to JsonObject(emptyMap()))),
                ),
            )
        shapes.forEach { tables ->
            assertEquals(SoundTable(emptyList(), emptyList()), pack(tables))
        }
        assertEquals(SoundTable(emptyList(), emptyList()), SoundTable.of(plain))
    }
}

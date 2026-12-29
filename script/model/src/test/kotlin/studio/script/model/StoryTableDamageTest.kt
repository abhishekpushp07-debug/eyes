package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackEnvelope
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryTable
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class StoryTableDamageTest {
    @Serializable
    private data class Lamps(
        val lit: List<Int> = emptyList(),
        val order: Map<String, Int> = emptyMap(),
    )

    /** A phase table that computes a time while it is read, as any lane or watch will. */
    @Serializable
    private data class Shift(
        val month: Int,
    ) {
        @Transient
        val start: StoryInstant = StoryInstant(StoryDate(2028, month, 1), StoryClock(0))
    }

    @Serializable
    private data class Checked(
        val n: Int,
    ) {
        init {
            check(n > 0)
        }
    }

    private val lamps = StoryTable("lamps", Lamps.serializer())
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "", StoryDate(2028, 1, 1), "")
    private val plain = EpisodePack(header, emptyList())
    private val nothing = JsonObject(emptyMap())
    private val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = seasons)
    private val old =
        TitlePack(manifest, Cast(emptyList()), emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)

    @Test
    fun damagedByDate() {
        val table = StoryTable("shift", Shift.serializer())
        assertNull(table.of(plain.withTables(mapOf("shift" to JsonObject(mapOf("month" to JsonPrimitive(13)))))))
    }

    @Test
    fun damagedByCheck() {
        val table = StoryTable("checked", Checked.serializer())
        assertNull(table.of(plain.withTables(mapOf("checked" to JsonObject(mapOf("n" to JsonPrimitive(0)))))))
    }

    @Test
    fun damagedByShapeAndUnknownKey() {
        val shapes =
            listOf(
                JsonObject(mapOf("lit" to JsonArray(listOf(JsonPrimitive("x"))))),
                JsonObject(mapOf("lit" to nothing)),
                JsonObject(mapOf("unknown" to JsonPrimitive(1))),
                JsonObject(mapOf("lit" to JsonArray(listOf(JsonPrimitive(1.5))))),
                JsonObject(mapOf("lit" to JsonArray(listOf(JsonPrimitive(99999999999L))))),
            )
        for (raw in shapes) assertNull(lamps.of(plain.withTables(mapOf("lamps" to raw))), "$raw")
        for (raw in shapes) assertNull(lamps.of(old.copy(tables = mapOf("lamps" to raw))), "$raw")
    }

    @Test
    fun emptyTableInsideDecodedBytesLeavesNoTrace() {
        val text = plain.encode().decodeToString().dropLast(1) + ",\"tables\":{\"lamps\":{}}}"
        val decoded = assertNotNull(EpisodePack.decode(text.encodeToByteArray()).getOrNull())
        assertNull(lamps.of(decoded), "read")
        assertEquals(StructureHash.of(plain), StructureHash.of(decoded), "structure")
    }

    @Test
    fun emptyTableInATitleLeavesNoTrace() {
        assertContentEquals(old.encode(), old.copy(tables = mapOf("lamps" to nothing)).encode())
    }

    @Test
    fun emptyTableInAnEpisodeLeavesNoTrace() {
        assertContentEquals(
            plain.withHashes().encode(),
            plain.withTables(mapOf("lamps" to nothing)).withHashes().encode(),
        )
        val filled = plain.withTables(mapOf("lamps" to lamps.encode(Lamps(listOf(1)))))
        assertContentEquals(plain.withHashes().encode(), filled.withTables(emptyMap()).withHashes().encode())
    }

    /** Its number is read before its hash is checked, but whoever opens it only learns that it cannot be read here. */
    @Test
    fun aNewerPackIsRefusedAndNeverHalfRead() {
        val pack = plain.withTables(mapOf("lamps" to lamps.encode(Lamps(listOf(1)))))
        val newer =
            pack
                .withHashes()
                .encode()
                .decodeToString()
                .replace("\"formatMinor\":2", "\"formatMinor\":3")
        assertIs<Outcome.Err>(PackCodec.V1.decode(PackEnvelope.encode(newer.encodeToByteArray())))
        val unknown = plain.encode().decodeToString().dropLast(1) + ",\"formatMinor\":3,\"later\":{\"x\":1}}"
        assertIs<Outcome.Err>(EpisodePack.decode(unknown.encodeToByteArray()))
    }

    @Test
    fun tablesSurviveEveryCopyOfAPack() {
        val tables = mapOf("lamps" to lamps.encode(Lamps(listOf(1), mapOf("b" to 1, "a" to 2))))
        val pack = plain.withTables(tables)
        assertEquals(
            tables,
            pack
                .withHashes()
                .withInfoPages(emptyList())
                .withAssets(true, emptyList())
                .tables,
        )
        assertEquals(tables, old.copy(tables = tables).copy(release = true).tables)
        val restored = assertNotNull(PackCodec.V1.decode(PackCodec.V1.encode(pack)).getOrNull())
        assertEquals(lamps.of(pack), lamps.of(restored))
        // Packs are canonical, so a map comes back by its keys. Where order counts, a table uses a list.
        val order = lamps.of(restored)?.order.orEmpty()
        assertEquals(listOf("a", "b"), order.keys.toList())
    }
}

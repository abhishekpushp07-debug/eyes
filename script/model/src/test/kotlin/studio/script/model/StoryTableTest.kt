package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryTable
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class StoryTableTest {
    @Serializable
    private data class Lamps(
        val lit: List<Int>,
        val note: String = "",
    )

    private val lamps = StoryTable("lamps", Lamps.serializer())
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), ONE, "", StoryDate(YEAR, ONE, ONE), "")
    private val plain = EpisodePack(header, emptyList())

    @Test
    fun aPackWithoutTablesKeepsItsBytesItsHashAndItsVersion() {
        val empty = plain.withTables(mapOf("lamps" to JsonObject(emptyMap())))
        assertContentEquals(plain.encode(), empty.encode())
        assertEquals(StructureHash.of(plain), StructureHash.of(empty))
        val text = plain.encode().decodeToString()
        assertFalse("tables" in text)
        assertFalse("formatMinor" in text)
        assertNull(lamps.of(plain))
    }

    /** Every row is known by its number, so an update must not take one out or put one in unseen. New words change nothing. */
    @Test
    fun aPillThatLosesItsRowIsAnotherStructure() {
        val pill = { words: String ->
            val event = SysEvent("weather", mapOf("text" to words))
            StructureHash.of(EpisodePack(header, listOf(Op.Sys(event))))
        }
        assertEquals(pill("Rain"), pill("Snow"))
        assertNotEquals(pill("Rain"), pill(""))
    }

    @Test
    fun aTableTravelsInsideAPackAndIsReadOnce() {
        val pack = plain.withTables(mapOf(lamps.name to lamps.encode(Lamps(listOf(ONE))))).withHashes()
        assertEquals(STORY, pack.formatMinor)
        val restored = assertNotNull(PackCodec.V1.decode(PackCodec.V1.encode(pack)).getOrNull())
        assertEquals(pack, restored)
        assertEquals(Lamps(listOf(ONE)), lamps.of(restored))
        assertSame(lamps.of(restored), lamps.of(restored))
        val other = plain.withTables(mapOf(lamps.name to lamps.encode(Lamps(listOf(STORY)))))
        assertNotEquals(StructureHash.of(pack), StructureHash.of(other))
        assertNotEquals(StructureHash.of(plain), StructureHash.of(other))
    }

    @Test
    fun aDamagedTableReadsAsAbsentAndNeverThrows() {
        val wrong = JsonObject(mapOf("lit" to JsonPrimitive("yes")))
        val pack = plain.withTables(mapOf(lamps.name to wrong))
        assertNull(lamps.of(pack))
        assertNull(lamps.of(pack))
    }

    @Test
    fun aTitleCarriesTablesTheSameWay() {
        val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
        val manifest = TitleManifest(TitleId("sample"), "Sample", ONE, ONE, seasons = seasons)
        val cast = Cast(emptyList())
        val old = TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        assertFalse("tables" in old.encode().decodeToString())
        val title = old.copy(tables = mapOf(lamps.name to lamps.encode(Lamps(emptyList(), "off"))))
        val restored = assertNotNull(TitlePack.decode(title.encode()).getOrNull())
        assertEquals("off", lamps.of(restored)?.note)
    }

    @Test
    fun aNewTargetAsksForTheNewerReaderAndAStaleNumberIsRefused() {
        val moment = Moment(AssetId("clip"), ONE)
        for (target in listOf(moment, SetOf(setOf(moment)), Target.Sequence(listOf(moment)))) {
            val options = listOf(OptionDef("Here", targets = listOf(target)))
            val ask = InteractionDef(Presentation.TOOL, "wall", Resolution.COMMIT, "When", null, options)
            val pack = EpisodePack(header, emptyList(), listOf(ask))
            assertEquals(STORY, pack.formatMinor)
            assertEquals(pack, EpisodePack.decode(pack.encode()).getOrNull())
            val stale = pack.encode().decodeToString().replace("\"formatMinor\":2", "\"formatMinor\":3")
            val refused = assertIs<Outcome.Err>(EpisodePack.decode(stale.encodeToByteArray()))
            assertTrue(refused.problems.all { it.code == ProblemCode.PACK_FORMAT_TOO_NEW })
        }
    }

    private companion object {
        const val ONE = 1
        const val STORY = 2
        const val YEAR = 2028
    }
}

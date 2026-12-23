package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CatalogTest {
    private val ids = File("src/test/fixtures/catalog-ids.txt").readLines().map(::TitleId)
    private val first = EpisodeRef(EpisodeId("a"), FIRST, "a.txt", "One", "Opening detail")
    private val second = EpisodeRef(EpisodeId("b"), SECOND, "b.txt", "Two", "Middle detail")
    private val next = EpisodeRef(EpisodeId("c"), FIRST, "c.txt", "Three", "Future detail")
    private val title =
        TitleManifest(
            id = ids.first(),
            name = "Example",
            version = FIRST,
            engineApi = EngineApi.CURRENT,
            blurb = "A small mystery",
            cover = AssetId("cover"),
            banner = AssetId("banner"),
            contentNote = "General audiences",
            seasons =
                listOf(
                    SeasonDef(SeasonId("s1"), "First", listOf(first, second)),
                    SeasonDef(SeasonId("s2"), "Next", listOf(next)),
                ),
        )

    @Test
    fun orderAndFindSurviveSerializationAndSourceMutation() {
        val entry = CatalogEntry.from(title)
        val empty = TitleManifest(ids.last(), "Another", FIRST, EngineApi.CURRENT, seasons = emptyList())
        val entries = mutableListOf(entry, CatalogEntry.from(empty))
        val catalog = Catalog(entries)
        entries.clear()
        val json = Json.encodeToString(Catalog.serializer(), catalog)
        val decoded = Json.decodeFromString(Catalog.serializer(), json)
        assertEquals(ids, decoded.entries.map { it.id })
        assertEquals(entry, decoded.find(ids.first()))
        assertNull(decoded.find(TitleId("missing")))
        assertFalse(json.contains(".txt"))
        assertFalse(json.contains("detail"))
    }

    @Test
    fun onlyRevealsLoglinesThroughTheFurthestStartedEpisode() {
        val entry = CatalogEntry.from(title, setOf(second.id))
        assertEquals(listOf(FIRST, SECOND), entry.seasons.map { it.number })
        assertEquals(listOf(first.logline, second.logline, null), entry.loglines())
        assertEquals(title.banner, entry.banner)
        assertEquals(title.contentNote, entry.contentNote)
        assertTrue(CatalogEntry.from(title, setOf(EpisodeId("missing"))).loglines().all { it == null })
        assertEquals(next.logline, CatalogEntry.from(title, setOf(next.id)).loglines().last())
        val json = Json.encodeToString(CatalogEntry.serializer(), entry)
        assertFalse(json.contains("Future detail"))
    }

    private fun CatalogEntry.loglines(): List<String?> =
        seasons.flatMap { season -> season.episodes.map { it.logline } }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}

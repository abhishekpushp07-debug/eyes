package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class TitleManifestTest {
    private val episode = EpisodeRef(EpisodeId("e1"), FIRST, "e1.txt")
    private val season = SeasonDef(SeasonId("s1"), "Opening", listOf(episode))

    @Test
    fun minimalManifestRoundTripsWithDefaults() {
        val original = manifest(listOf(season))
        val json = Json.encodeToString(TitleManifest.serializer(), original)
        val decoded = Json.decodeFromString(TitleManifest.serializer(), json)
        assertEquals(original, decoded)
        assertEquals("en", decoded.locale)
        assertEquals(AttentionMode.FOLLOW, decoded.attention)
        assertEquals(decoded, decoded.validate().getOrNull())
        assertFrozen(decoded.seasons)
        assertFrozen(decoded.seasons.single().episodes)
    }

    @Test
    fun duplicateIdsIdentifyTheSecondField() {
        val repeated = SeasonDef(season.id, "Second", emptyList())
        val problem = manifest(listOf(season, repeated)).validate().problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_DUPLICATE_ID, problem.code)
        assertEquals("seasons[1].id", problem.ref?.file)
        val duplicateEpisode = SeasonDef(SeasonId("s2"), "Second", listOf(episode))
        val duplicate = manifest(listOf(season, duplicateEpisode)).validate().problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_DUPLICATE_ID, duplicate.code)
    }

    @Test
    fun sourceMutationsCannotChangeAConstructedTitle() {
        val episodes = mutableListOf(episode)
        val seasons = mutableListOf(SeasonDef(season.id, season.name, episodes))
        val title = manifest(seasons)
        episodes.clear()
        seasons.clear()
        assertEquals(listOf(season), title.seasons)
    }

    private fun manifest(seasons: List<SeasonDef>): TitleManifest =
        TitleManifest(TitleId("sample-game"), "Sample", FIRST, EngineApi.CURRENT, seasons = seasons)

    private fun <T> assertFrozen(items: List<T>) {
        val exposed = items as? MutableList<T> ?: return
        assertFailsWith<UnsupportedOperationException> { exposed.clear() }
    }

    private companion object {
        const val FIRST = 1
    }
}

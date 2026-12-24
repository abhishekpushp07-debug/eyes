package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.session.ViewState
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class NotebookHistoryStateTest {
    @Test
    fun signedReferencesRoundTripButOnlyEarlierPagesOfThisSeasonSurviveARestart() {
        val current = EpisodeKey(TitleId("fixture"), SeasonId("s2"), NEXT)
        val earlier = ViewState.PagePin(current.season.value, FIRST, PAGE)
        val other = earlier.copy(season = "s1")
        val later = earlier.copy(episode = NEXT.inc())
        val pins = persistentListOf(earlier, earlier.copy(episode = NEXT), other, later, earlier)
        val player =
            ViewState.Player(
                coached = persistentListOf("compare"),
                draft = ViewState.Draft(PAGE, persistentListOf("ink", null)),
                pagePins = pins,
            )
        val json = Json { encodeDefaults = true }
        val serializer = ViewState.serializer()
        assertFalse("player" in json.encodeToString(serializer, ViewState()))
        val saved = ViewState(player = player)
        val restored = json.decodeFromString(serializer, json.encodeToString(serializer, saved))
        assertEquals(saved, restored)
        val reset = restored.starting(current)
        assertEquals(listOf(earlier), reset.pagePins)
        assertEquals(saved.coached, reset.coached)
        assertNull(reset.draft)
        assertTrue(reset.starting(current.copy(episode = FIRST)).pagePins.isEmpty())
    }

    private companion object {
        const val PAGE = 0
        const val FIRST = 1
        const val NEXT = 2
    }
}

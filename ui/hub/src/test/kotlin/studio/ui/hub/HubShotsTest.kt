package studio.ui.hub

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import studio.script.model.EpisodeSummary
import studio.script.model.SeasonSummary
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HubShotsTest {
    @Test
    fun libraryInDaylightAndAtNight() {
        val pair = persistentListOf(sampleTitle(progress = ongoing), sampleTitle("River post"))
        val shelf = listOf("After dark", "Crossing", "Westbound", "Weather", "Arrival", "Low tide")
        capture("empty", HubState.Ready(persistentListOf()))
        capture("pair", HubState.Ready(pair))
        capture("fold", HubState.Ready(shelf.map { sampleTitle(it) }.toPersistentList()), ShotConfig.FoldOpen)
        capture("loading", HubState.Loading)
        capture("error", HubState.Error)
    }

    @Test
    fun progressAndLastPlayedRemainIndependentForEachTitle() {
        val new = sampleTitle("A")
        val active = sampleTitle("B", ongoing)
        val done = sampleTitle("C", HubProgress(finishedEpisodes = EPISODES))
        val shelf = HubState.Ready(persistentListOf(new, active, done))
        assertEquals(active, shelf.resume)
        assertEquals("New", new.status)
        assertEquals("Finished", done.status)
        assertEquals("Episode 3 of 6", active.status)
        assertNull(shelf.copy(titles = persistentListOf(new, done)).resume)
        assertEquals(new, shelf.copy(lastTitle = new.id).resume)
    }

    private fun capture(
        name: String,
        state: HubState,
        device: ShotConfig = ShotConfig.PhoneTall,
    ) {
        Shot.matrix("hub-$name", scales = listOf(NORMAL), devices = listOf(device)) {
            // Capture settled progress. The launch transition has its own clocked screenshots.
            StudioTheme(dark = Studio.dark, reduceMotion = true) {
                HubScreen(state, {}, {}, {})
            }
        }
    }
}

internal fun sampleTitle(
    name: String = "After dark",
    progress: HubProgress = HubProgress(),
): HubTitle {
    val names = listOf("The station", "Northbound", "Receipt", "Another day", "At the gate", "Sunday")
    val episodes = names.mapIndexed { i, label -> EpisodeSummary(EpisodeId("ep-${i.inc()}"), i.inc(), label) }
    val season = SeasonSummary(SeasonId("first"), FIRST, "First season", episodes)
    val entry =
        CatalogEntry(
            id = TitleId(name.lowercase().replace(' ', '-')),
            name = name,
            version = FIRST,
            blurb = "A parcel arrives on the last train. Follow its route through the city before dawn.",
            cover = null,
            seasons = listOf(season),
            engineApi = FIRST,
            contentNote = "Ages 16 and up · Suspense and loss",
        )
    return HubTitle(entry, progress, episodes.associate { it.id to "May ${it.number}" }.toPersistentMap())
}

internal val ongoing = HubProgress(currentEpisode = CURRENT, fraction = HALFWAY, finishedEpisodes = DONE)
internal const val EPISODES = 6
private const val CURRENT = 3
private const val HALFWAY = 0.55
private const val DONE = 2
private const val NORMAL = 1f
private const val FIRST = 1

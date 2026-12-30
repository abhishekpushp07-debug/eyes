package studio.apps.casefile

import studio.apps.casefile.PlayedSeason.Line
import studio.engine.casefile.caseFile
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class OriginTest {
    @Test
    fun `from every exhibit the link lands on the row that brought it`() =
        PlayedSeason().use { season ->
            for (evening in season.evenings) {
                if (evening != season.tonight) season.next()
                val file = season.ask { caseFile(state.value) }
                val landed = file.exhibits.associate { it.pin to season.ask { origin(it, season.title) } }
                assertEquals(season.brought.keys, landed.keys, "Evening $evening")
                for ((pin, route) in landed) {
                    assertEquals(season.brought[pin], route?.let { season.place(it) }, "$pin on evening $evening")
                }
                assertTrue(landed.values.any { it != null })
            }
        }

    /** The conversation puts earlier evenings above its first row, under keys that count down in the whole season. */
    private fun PlayedSeason.place(route: AppRoute): PlayedSeason.Place {
        val thread = route.thread ?: return PlayedSeason.Inside(route.app)
        val key = checkNotNull(route.at)
        assertEquals(
            title.cast.threads
                .single { it.id == thread }
                .host,
            route.app,
        )
        val row =
            ask { history(thread) }.single {
                val tonight = it.episode == tonight && it.item.seq.toLong() == key
                tonight || key == Int.MIN_VALUE.toLong() - it.seq
            }
        return Line(row.episode, thread, row.item.seq)
    }
}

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

    /** The paper stays in the file. The way to the message that brought it is there when its phone is in his hand again. */
    @Test
    fun `no link leads to a conversation on another phone`() {
        val chats = PlayedSeason().use { season -> season.brought.values.mapNotNull { (it as? Line)?.thread } }
        PlayedSeason(elsewhere = setOf(chats.first())).use { season ->
            val file = season.ask { caseFile(state.value) }
            val links = file.exhibits.associate { it.thread to season.ask { origin(it, season.title) } }
            assertTrue(chats.first() in links)
            for ((chat, link) in links) if (chat != null) assertEquals(chat != chats.first(), link != null, "$chat")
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

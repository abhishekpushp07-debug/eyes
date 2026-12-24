package studio.engine

import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.search.shownText
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.world.Item
import studio.kernel.Fold
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class EarlierSearchTest {
    @Test
    fun firstLookupIndexesOnlyFinishedMessagesAndRestartDiscardsTheirAddresses() {
        val title = sample().first
        val prior = finishedEpisode(title.manifest.id.value, SECONDS)
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(prior.after).getOrNull())
        val known =
            title.cast.threads
                .filterNot { it.kind == ThreadKind.ARCHIVE }
                .map { it.id }
        val (thread, bubble) =
            prior.world.threads.entries.firstNotNullOf { (thread, rows) ->
                if (thread !in known) return@firstNotNullOf null
                rows.items
                    .filterIsInstance<Item.Bubble>()
                    .firstOrNull { it.seq > NONE && it.at != null && Fold.tokens(it.body.shownText()).isNotEmpty() }
                    ?.let { thread to it }
            }
        val term = Fold.tokens(bubble.body.shownText()).first()
        SaveRig(store).use { rig ->
            val session = openNextEpisode(rig)
            PhoneSearch(session, title).use { index ->
                check(index.query(term).none { it.earlier != null })
                val at = checkNotNull(bubble.at)
                checkEarlierDay(rig, index, at)
                val match =
                    index.query(term, thread = thread).single {
                        it.earlier?.episode == FIRST && it.earlier.item.seq == bubble.seq
                    }
                assertEquals(bubble, match.earlier?.item)
                assertTrue(session.journal.inputs.isEmpty())
                restart(rig, session)
                assertEquals(NONE, index.countBetween(at, at))
                assertTrue(index.query(term).isEmpty())
            }
            rig.close(session)
        }
    }

    private fun openNextEpisode(rig: SaveRig): TitleSession {
        val session = rig.open()
        session.intent(Intent.StartEpisode(NEXT))
        rig.time.advance(NOW)
        session.intent(Intent.Unlock())
        rig.time.advance(NOW)
        return session
    }

    private fun checkEarlierDay(
        rig: SaveRig,
        index: PhoneSearch,
        at: StoryInstant,
    ) {
        var days = emptyList<StoryDate>()
        rig.time.scope.launch { days = index.days() }
        rig.time.advance(NOW)
        assertTrue(at.date in days)
        assertTrue(index.countBetween(at, at) > NONE)
    }

    private fun restart(
        rig: SaveRig,
        session: TitleSession,
    ) {
        val oldPlayback = session.state.value.playback
        session.intent(Intent.View(ViewState(route = "title")))
        session.intent(Intent.RestartEpisode)
        rig.time.advance(NOW)
        session.intent(Intent.Unlock())
        rig.time.advance(NOW)
        assertTrue(session.state.value.playback != oldPlayback)
    }

    private companion object {
        const val FIRST = 1
        const val NEXT = 2
        const val NONE = 0
        const val NOW = 0L
        const val SECONDS = 70L
    }
}

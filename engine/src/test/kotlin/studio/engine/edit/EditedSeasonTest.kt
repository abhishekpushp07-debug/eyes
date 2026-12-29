package studio.engine.edit

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.query.timeline
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.History
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** An edit that comes in another episode than its message. */
@Suppress("MagicNumber")
internal class EditedSeasonTest {
    private suspend fun History.words(
        thread: ThreadId,
        season: SeasonState,
        revealed: Int,
    ): List<String> = rows(thread, season, revealed).map { it.item }.words()

    private suspend fun History.rows(
        thread: ThreadId,
        season: SeasonState,
        revealed: Int,
    ): List<HistoryItem> = thread(thread, season, Night(morning, season).at(revealed).view)

    private fun history() = History(title) { if (it.episode == 1) evening else morning }

    @Test
    fun anEditOfTodayReachesTheLineOfYesterday() =
        runTest {
            val one = finished(evening).season
            val history = history()
            val before = listOf("The gate is open", "Bring nobody", "Good morning")
            assertEquals(before, history.words(well, one, 1))
            assertEquals(listOf("The gate is open", "Bring everybody", "Good morning"), history.words(well, one, 2))
            val old = listOf("Last winter", "Last spring")
            assertEquals(old + "Nothing here" + old, history.words(yard, one, 2))
            assertEquals(old + "Something here" + old, history.words(yard, one, 3))
            // A search result is opened by the row it was found in.
            assertSame(history.rows(well, one, 2)[1].item, history.rows(well, one, 3)[1].item)
            val today = Night(morning, one).at()
            assertEquals(listOf("Good morning"), today.timeline(open).items.words())
            // Only the season knows that there is something newer to change than what stood there before the story.
            assertEquals(old + "(Something here)", today.timeline(OpContext.InThread(yard)).items.words())
        }

    @Test
    fun anEpisodePlayedAgainDoesNotKnowItsOwnEnd() =
        runTest {
            val two = finished(morning, finished(evening).season).season
            val again = history().rows(well, two, 1).filter { it.episode == 1 }.map { it.item }
            assertEquals(listOf("The gate is open", "Bring nobody"), again.words())
            val later = history().rows(well, two, 2).filter { it.episode == 1 }.map { it.item }
            assertEquals(listOf("The gate is open", "Bring everybody"), later.words())
        }

    @Test
    fun theSearchFindsTheWordsThatTodayPutIntoYesterday() {
        val store = AtomicStore(MemoryFileSpace())
        val ended = finished(evening)
        checkNotNull(store.save(ended).getOrNull())
        val packs = SamplePacks { _, number -> title to if (number == 1) evening else morning }
        SaveRig(store, title.manifest.id, packs).use { rig ->
            val session = rig.open()
            session.intent(Intent.StartEpisode(2))
            rig.time.advance(0)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(open))
            rig.time.advance(0)
            PhoneSearch(session, title).use { search ->
                val found = linkedMapOf<Int, List<String>>()
                repeat(400) {
                    rig.time.scope.launch { search.prepareHistory() }
                    rig.time.advance(100)
                    val seen = session.state.value.view.revealed
                    rig.time.scope.launch { search.prepareHistory() }
                    rig.time.advance(0)
                    if (session.state.value.view.revealed == seen) found[seen] = search.found()
                }
                assertEquals(listOf("nobody"), found[1])
                assertEquals(listOf("everybody"), found[2])
            }
            rig.close(session)
        }
    }

    private fun PhoneSearch.found() =
        listOf("nobody", "everybody").filter { words -> query(words).any { it.earlier?.item is Item.Bubble } }
}

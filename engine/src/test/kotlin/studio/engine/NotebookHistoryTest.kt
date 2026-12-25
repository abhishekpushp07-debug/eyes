package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import studio.engine.query.signedPage
import studio.engine.save.CurrentEpisode
import studio.engine.session.History
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class NotebookHistoryTest {
    @Test
    fun replayKeepsOnlySignedWordsAndNeverShowsTheReplacedSeason() =
        runTest {
            val (title, sample) = sample()
            val pack = notebookPack(sample)
            val start = Vm.run(pack, World.start(title, pack)).world
            val first = Input.Fill(FIRST, listOf(SECOND))
            val second = Input.Fill(SECOND, listOf(SECOND))
            val partial = checkNotNull(Vm.apply(pack, start, first).getOrNull()).world
            assertNull(pack.signedPage(partial, FIRST))
            val done = checkNotNull(Vm.apply(pack, partial, second).getOrNull()).world
            val result = checkNotNull(done.result)
            val journal = Journal().append(first).append(second)
            val current =
                CurrentEpisode(done.episode, pack.header.contentHash, pack.header.structureHash, journal = journal)
            val replay = ReplayCodes(title, pack, result).record(current)
            val season = SeasonState().record(result.copy(replay = replay))
            var reads = FIRST
            val history =
                History(title) {
                    reads++
                    pack
                }
            val next = done.episode.copy(episode = done.episode.episode.inc())
            val pages = history.pages(next, season)
            assertEquals(listOf(SECOND, FIRST), pages.map { it.number })
            for (signed in pages) {
                assertEquals(done.episode, signed.episode)
                assertEquals(pack.header.date, signed.date)
                assertEquals(listOf("Found ", null), signed.lines.single().toList())
                assertEquals(listOf(WRITTEN), signed.written?.toList())
                assertEquals(listOf(WRITTEN), signed.bank.toList())
            }
            assertTrue(history.pages(done.episode, season).isEmpty())
            assertEquals(pages, history.pages(next, season))
            assertEquals(SECOND, reads)
            assertTrue(history.pages(next, SeasonState()).isEmpty())
            val broken = result.copy(replay = replay.copy(codes = persistentListOf(Int.MAX_VALUE)))
            assertTrue(history.pages(next, SeasonState().record(broken)).isEmpty())
        }

    private fun notebookPack(sample: EpisodePack): EpisodePack {
        val line = listOf(PagePart.Text("Found "), PagePart.Blank(ANSWER))
        val page = PageDef(listOf(line), listOf(ANSWER, WRITTEN))
        val ops = listOf(Op.Page(FIRST), Op.Page(SECOND), Op.Lock("End", true))
        return EpisodePack(sample.header, ops, pages = listOf(page, page, page))
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val ANSWER = "blue"
        const val WRITTEN = "red"
    }
}

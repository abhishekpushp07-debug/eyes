package studio.engine.ending

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.casefile.with
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.SeasonState
import studio.kernel.EndingId
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Turn
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Saves of a second road and of a finished season, opened by the loader that opens every other save. */
internal class SecondRoadTest {
    private fun opened(
        file: SaveFile,
        title: TitlePack,
        table: EndingTable? = null,
        check: (first: SessionState, later: SessionState) -> Unit,
    ) {
        val slot = AtomicStore(MemoryFileSpace())
        assertIs<Outcome.Ok<Unit>>(slot.save(file))
        val packs = SamplePacks { id, episode -> title to sample(id, episode).second.with(table) }
        SaveRig(slot, title.manifest.id, packs).use { rig ->
            val session = rig.open()
            val first = session.state.value
            rig.time.advance(LONG)
            check(first, session.state.value)
            rig.close(session)
        }
    }

    /** No pack before the last episode knows of an end. */
    private fun EpisodePack.with(table: EndingTable?): EpisodePack =
        if (table == null || header.episode < table.after) {
            this
        } else {
            with(interactions, direction + (EndingTable.TABLE.name to EndingTable.TABLE.encode(table)))
        }

    @Test
    fun everyCutOpensWithTheQuestionInHisHandAndNothingRingsAgain() {
        for (season in listOf("mini", "p72").map(::Seasons)) {
            val file = season.play(SEED)
            for ((index, result) in file.season.results.withIndex()) {
                val episode = index.inc()
                for (record in result.attempts.filter { it.settled != null }) {
                    val cut = file.cut(season.title, season.pack(episode), Turn(episode, record.index, ROADS), LONG)
                    val shuffled = assertNotNull(cut?.file?.current).seed
                    assertEquals(result.replay.seed, shuffled, "every list stands in the order he knows")
                    opened(assertNotNull(cut).file, season.title) { first, later ->
                        val name = "question ${record.index} of ${first.episode}"
                        assertEquals(SessionStatus.PLAYING, first.status, name)
                        assertEquals(
                            first.view.raw.seq,
                            first.view.revealed,
                            "$name: all that came before stands there",
                        )
                        val asked = assertNotNull(first.interaction, name)
                        assertTrue(record.index in first.view.raw.pending.optional || record.index == asked.index, name)
                        assertEquals(asked.context, first.decisionContext, "$name: he can answer at once")
                        assertEquals(first.decisionContext, later.decisionContext, name)
                        assertEquals(
                            first.view.revealed to first.restoredThrough,
                            later.view.revealed to later.restoredThrough,
                        )
                    }
                }
            }
        }
    }

    /** Killed and opened again at each step, he is where he was. Without a table nothing comes after the last lock. */
    @Test
    fun hisPlaceAfterTheLastLockIsReadFromTheSave() {
        val season = Seasons("p72")
        val last = season.episodes.last
        val ending = EndingTable.Ending(EndingId("one"), "One", listOf(EndingTable.Row()))
        val table = EndingTable(last.dec(), listOf(ending), epilogue = true)
        val whole = season.play(SEED)
        val names = listOf(false, true)
        val seen =
            whole.season.results.indices.map { index ->
                val results = whole.season.results.subList(NONE, index.inc())
                val file = whole.copy(season = SeasonState(results.toPersistentList()))
                var here = emptyList<Afterwards>()
                opened(file, season.title, table) { first, _ -> here = names.map(first::afterwards) }
                opened(file, season.title) { first, _ -> assertEquals(Afterwards.STORY, first.afterwards(true)) }
                here
            }
        val before = List(last - names.size) { listOf(Afterwards.STORY, Afterwards.STORY) }
        val after = listOf(listOf(Afterwards.CREDITS, Afterwards.WAITING), listOf(Afterwards.OVER, Afterwards.OVER))
        assertEquals(before + after, seen)
    }

    private companion object {
        const val NONE = 0
        const val SEED = 3L
        const val ROADS = 2
        const val LONG = 60_000L
    }
}

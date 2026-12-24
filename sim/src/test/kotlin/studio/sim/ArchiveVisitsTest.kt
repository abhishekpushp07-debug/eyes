package studio.sim

import org.junit.Test
import studio.engine.world.World
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ARCHIVED = 2
private const val ORIGINAL = 60
private const val READING = 15

internal class ArchiveVisitsTest {
    @Test
    fun ordinaryPreexistingChatsDoNotAddAnyHistoryToTheRoute() {
        val data = LocalSimulation.mini
        val title = data.title
        val threads =
            title.cast.threads.map { thread ->
                if (thread.kind == ThreadKind.ARCHIVE) {
                    ThreadDef(
                        thread.id,
                        thread.written,
                        ThreadKind.CHAT,
                        thread.title,
                        thread.host,
                        thread.members,
                        true,
                    )
                } else {
                    thread
                }
            }
        val start = World.start(title.copy(cast = Cast(title.cast.contacts, threads)), data.episodes.first())
        val id = requireNotNull(title.seeds).entries.first().thread
        assertEquals(
            ARCHIVED,
            start.threads
                .getValue(id)
                .items.size,
        )
        assertTrue(ArchiveVisits(start).open(OpContext.InThread(id)).isEmpty())
    }

    @Test
    fun theFirstVisitReadsTheSeededHistoryOnlyOnceAndLeavesTheWorldAlone() {
        val data = LocalSimulation.mini
        val start = World.start(data.title, data.episodes.first())
        val id =
            start.cast.threads
                .first { it.kind == ThreadKind.ARCHIVE }
                .id
        val context = OpContext.InThread(id)
        val visits = ArchiveVisits(start)
        val before = start.seq
        assertTrue(visits.open(OpContext.InScene).isEmpty())
        val history = visits.open(context)
        assertEquals(
            start.threads
                .getValue(id)
                .items
                .toList(),
            history,
        )
        assertEquals(ARCHIVED, history.size)
        assertEquals(
            ORIGINAL,
            data.episodes
                .first()
                .ops.size + history.size,
        )
        assertEquals(READING, history.sumOf { countWords(it.body.readable()) })
        assertTrue(history.all { it.seq < LIVE_BOUNDARY })
        assertTrue(history.zipWithNext().all { (left, right) -> left.seq < right.seq })
        assertTrue(visits.open(context).isEmpty())
        assertEquals(before, start.seq)
    }
}

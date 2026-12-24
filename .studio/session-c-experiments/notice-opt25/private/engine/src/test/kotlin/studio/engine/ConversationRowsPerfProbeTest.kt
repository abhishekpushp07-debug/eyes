package studio.engine

import com.sun.management.ThreadMXBean
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.testkit.VirtualDirector
import java.lang.management.ManagementFactory
import kotlin.test.Test

internal class ConversationRowsPerfProbeTest {
    @Test
    fun fiveThousandIncomingRowsAndNoOtherVisibleThreads() {
        val (title, ep) = sample()
        val base = World.start(title, ep)
        val id = base.cast.threads.first { it.kind == ThreadKind.CHAT }.id
        val sender = base.cast.contacts.first { it.kind == ContactKind.PERSON }.id
        val count = 5_000
        val line = Body.Text("short")
        val rows = List(count) { Item.Bubble(it + 1, StoryInstant(10L), sender, line) }.toPersistentList()
        val world = base.copy(threads = persistentMapOf(id to ThreadState(rows)), seq = count)
        fun state(at: Int) = SessionState(RevealedWorld(world, at, ep), DirectorState(revealed = at), SessionStatus.PLAYING)
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val states = MutableStateFlow(state(0))
        VirtualDirector({_, _ -> states}, {it}).use { time ->
            var emissions = 0
            var total = 0
            time.observe(Selectors(states).conversationRows) {
                emissions++
                total = it.singleOrNull()?.row?.unread ?: 0
            }
            repeat(100) { states.value = state(it + 4_500) }
            val size = 400
            val sequence = (count - size + 1 .. count).map(::state)
            val before = emissions
            val start = System.nanoTime()
            val alloc = bean.currentThreadAllocatedBytes
            for (snapshot in sequence) states.value = snapshot
            val allocation = (bean.currentThreadAllocatedBytes - alloc) / size
            val elapsed = (System.nanoTime() - start) / size
            check(total == count && emissions - before == size)
            println("ROWS_COUNT\t$count\t$size\t$allocation\t$elapsed")
            val end = states.value
            val unrelated = List(size) { end.copy(director = end.director.copy(locked = it % 2 == 0)) }
            val after = emissions
            val changed = bean.currentThreadAllocatedBytes
            for (snapshot in unrelated) states.value = snapshot
            val unrelatedBytes = (bean.currentThreadAllocatedBytes - changed) / size
            check(emissions == after)
            println("UNRELATED_COUNT\t$size\t$unrelatedBytes")
        }
    }
}

package studio.apps.chat

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.RevealedRows
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.Stream
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationBudget
import studio.apps.chat.timeline.rememberRowLayouts
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import java.lang.management.ManagementFactory
import java.lang.ref.Reference
import java.util.logging.Logger
import javax.management.ObjectName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Retain the VM world, selector prefix, reverse list and full caches. Native graphics are outside the JVM budget.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelineMemoryTest {
    private val log = Logger.getLogger("TimelineMemory")
    private val fixture = ArtworkEpisode()
    private val owner = OpContext.InThread(fixture.thread)
    private val budget = conversationBudget

    @Test
    fun reverseViewAndFullMeasuredCachesStayUnderSixMegabytes() {
        val revision = mutableLongStateOf(0L)
        lateinit var cache: RowLayouts<TextLayoutResult>
        withConversation(content = {
            cache = rememberRowLayouts(360, revision.longValue, budget, style = { TextStyle(fontSize = 16.sp) })
        }) { view ->
            // Warm class loading and font resolution. Begin each sample with a fresh layout window.
            sample(cache)
            val deltas =
                List(5) {
                    revision.longValue++
                    view.settleChat()
                    sample(cache)
                }
            val median = deltas.sorted()[2]
            val largest = deltas.max()
            log.info(
                "engine_rows=2000 shared_items=2000 cached_rows=${budget.rows} cached_texts=${budget.texts} " +
                    "heap_bytes=$deltas median=$median",
            )
            assertTrue(median > 0, "Inconclusive JVM samples: $deltas")
            assertTrue(largest <= 6_000_000, "Retained $largest bytes. " + topClassesIfExceeded(largest))
        }
    }

    private fun sample(cache: RowLayouts<TextLayoutResult>): Long {
        assertEquals(0, cache.retainedRows)
        assertEquals(0, cache.retainedTexts)
        val baseline = heap()
        val (world, state) = populated()
        val selector = Selectors(MutableStateFlow(state))
        val messages = RevealedRows(runBlocking { selector.timeline(owner).first() })
        val items = messages.items
        val rows = Timeline(Stream(messages, typing = false), { checkNotNull(it).seq.toLong() }, { RowKind.BUBBLE })
        val source = world.threads.getValue(fixture.thread).items
        assertEquals(2000, rows.size)
        for (index in source.indices) assertSame(source[index], rows[source.lastIndex - index])
        cache.prefetch(items.takeLast(budget.texts / 2).map { input(it as Item.Bubble) })
        val retained = heap() - baseline
        Reference.reachabilityFence(world)
        Reference.reachabilityFence(selector)
        assertEquals(budget.rows, cache.retainedRows)
        assertEquals(budget.texts, cache.retainedTexts)
        Reference.reachabilityFence(rows)
        Reference.reachabilityFence(cache)
        return retained
    }

    private fun populated(): Pair<World, SessionState> {
        val sender =
            fixture.titlePack.cast.contacts
                .single { it.id != fixture.start.player }
                .id
        val ops =
            buildList {
                add(Op.Enter(owner))
                repeat(2000) { index ->
                    add(Op.Say(sender, Body.Text("A sample with varied words $index"), StoryInstant(1400L + index)))
                }
                add(Op.Say(fixture.start.player, Body.Text("Next")))
            }
        val pack = EpisodePack(fixture.pack.header, ops)
        val step = Vm.run(pack, World.start(fixture.titlePack, pack))
        assertEquals(Block.NeedsSend, step.block)
        val director = DirectorState(revealed = step.world.seq, locked = false, focus = owner)
        val view = RevealedWorld(step.world, director.revealed, pack)
        return step.world to SessionState(view, director, SessionStatus.PLAYING)
    }

    private fun input(bubble: Item.Bubble): BubbleInput {
        val time = checkNotNull(bubble.at).clock.format()
        return BubbleInput(bubble.seq.toLong(), (bubble.body as Body.Text).text, null, time)
    }

    private fun heap(): Long {
        val runtime = Runtime.getRuntime()
        repeat(3) { runtime.gc() }
        return runtime.totalMemory() - runtime.freeMemory()
    }

    private fun topClassesIfExceeded(bytes: Long): String {
        if (bytes <= 6_000_000) return ""
        val server = ManagementFactory.getPlatformMBeanServer()
        val histogram =
            server.invoke(
                ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram",
                arrayOf(emptyArray<String>()),
                arrayOf("[Ljava.lang.String;"),
            )
        return histogram
            .toString()
            .lineSequence()
            .drop(2)
            .take(3)
            .joinToString()
    }
}

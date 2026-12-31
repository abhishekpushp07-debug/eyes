package studio.engine.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.director.DirectorState.ThreadBeats
import studio.engine.session.StreamProjection.*
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item.Event
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindResolvedStream
import studio.script.compiler.lower.emitEvents
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.TimeResolver
import studio.script.compiler.sem.EventGrammar
import studio.script.model.AppDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.StreamEffect.Cut

class StreamPlaybackTest {
    private val app = AppId("feed")
    private val thread = ThreadId("room")
    private val apps = listOf(AppDef(app, "stream", "Frame"))
    private val grammar = EventGrammar(apps)
    private val words = StreamWords("viewers", "chat")
    private val notice = "Frame · T A 48 viewers"
    private val caption = "Again · chat \"☆\" · 51 viewers"
    private val key = """event("08:03 · Again")"""

    private inner class Episode(shift: Boolean, scene: Boolean = false) {
        val tail = if (scene) "You are at Hall · 333 viewers · chat \"☀\"" else "Stop"
        val lines = (if (shift) listOf("08:00 · $notice", "08:01 · $caption") else emptyList()) +
            listOf("08:02 · $notice", "08:03 · $caption", "08:04 · $tail")
        val items = lines.mapIndexed { i, text -> Event(text, SourceRef("synthetic", i + 1)) }
        val ast = EpisodeAst(1, "Test", StoryDate(2026, 1, 1), "", items)
        val times = assertNotNull(TimeResolver.resolve(ast, grammar::classify).getOrNull())
        val contexts = items.associate { it.ref to
            if ("Frame" in it.text) Context.InApp(app) else Context.InThread(thread)
        }
        val lowered = emitEvents(items, times, contexts, grammar)
        val ops = lowered.first
        val stream = assertNotNull(bindResolvedStream(
            "s", app, apps, ops, lowered.second, words, grammar, Anchors(items, times, contexts),
            SourceRef("test.bind.toml", 1), """event("08:02 · Frame")""", setOf(key),
            mapOf((if (scene) """event("08:04 · You are at")""" else key) to listOf(Cut)),
            if (scene) null else """event("08:04 · Stop")""",
        ).getOrNull())
        fun selector() = assertNotNull(stream.selector(apps, ops, words, 0..0, 2..2))
        fun index(id: Long) = StreamPlayback(id, ops, selector())

        // Re-create the VM's typed event values on every pass. No projection or reveal list is replayed.
        fun events(): List<Emit.ItemAdded> = buildList {
            var context: OpContext = OpContext.InScene
            for ((pc, op) in ops.withIndex()) {
                val row = when (op) {
                    is Op.Enter -> {
                        context = op.context
                        continue
                    }
                    is Op.Narrate -> Item.Narration(size + 1, op.at, op.beats)
                    is Op.Sys -> Item.Pill(size + 1, op.at, op.event)
                    is Op.Scene -> {
                        add(Emit.ItemAdded(context, Item.SceneHeader(size + 1, op.at, op.place), pc))
                        Item.Narration(size + 1, op.at, op.beats)
                    }
                    else -> error("Unexpected synthetic lowering")
                }
                add(Emit.ItemAdded(context, row, pc))
            }
        }
    }

    @Test fun replayTwiceAgainstEqualEarlierBodies() {
        val e = Episode(true)
        val at = assertNotNull(e.events()[2].item.at)
        val open = Live("s", app, "T", "A", at, viewers = 48L)
        val partial = open.copy(caption = listOf("Again"), effect = Cut)
        for (id in 1L..3L) {
            val index = e.index(id)
            val events = e.events()
            assertTrue(index.append(id, e.ops, events.take(2)))
            assertEquals(None, index.project(id, e.ops, 2, 2))
            assertTrue(index.append(id, e.ops, events.drop(2)))
            fun state(n: Int) = index.project(id, e.ops, n, n)
            assertEquals(open, state(3))
            val one = assertNotNull(index.progress(id, e.ops, 3, ThreadBeats(thread, listOf("Again"))))
            assertEquals(listOf(4, 7, 1), listOf(one.seq, one.pc, one.shown))
            assertEquals(partial, index.project(id, e.ops, 3, 3, one))
            val two = index.progress(id, e.ops, 3, ThreadBeats(thread, listOf("Again", "chat \"☆\"")))
            val more = partial.copy(caption = listOf("Again", "chat \"☆\""), reactions = "☆")
            assertEquals(more, index.project(id, e.ops, 3, 3, two))
            assertEquals(more.copy(caption = more.caption + "51 viewers", viewers = 51L), state(4))
            assertEquals(Ended("s", assertNotNull(events.last().item.at)), state(5))
        }
    }

    @Test fun staleProgressRejectedEvenWhenSequenceAndPcMatch() {
        val e = Episode(false)
        val old = e.index(1)
        val fresh = e.index(2)
        assertTrue(old.append(1, e.ops, e.events()))
        val progress = assertNotNull(old.progress(1, e.ops, 1, ThreadBeats(thread, listOf("Again"))))
        assertFalse(fresh.append(1, e.ops, e.events()))
        assertFalse(fresh.append(2, e.ops.toList(), e.events()))
        assertTrue(fresh.append(2, e.ops, e.events()))
        val base = fresh.project(2, e.ops, 1, 1)
        assertTrue(base is Live && base.caption.isEmpty())
        assertEquals(None, old.project(2, e.ops, 1, 1, progress))
        assertEquals(None, fresh.project(2, e.ops.toList(), 1, 1))
        assertEquals(None, fresh.project(2, e.ops, 2, 1))
        assertEquals(base, fresh.project(2, e.ops, 1, 1, progress))
        assertEquals(base, fresh.project(2, e.ops, 1, 1, StreamProgress(2, 2, 3, 2)))
        val cold = e.index(1)
        assertTrue(cold.append(1, e.ops, e.events()))
        assertEquals(base, cold.project(1, e.ops, 1, 1, progress))
        val valid = assertNotNull(cold.progress(1, e.ops, 1, ThreadBeats(thread, listOf("Again"))))
        assertEquals(base.copy(caption = listOf("Again"), effect = Cut), cold.project(1, e.ops, 1, 1, valid))
        assertNull(fresh.progress(2, e.ops, 1, ThreadBeats(thread, listOf("Wrong"))))
        assertNull(fresh.progress(2, e.ops, 1, ThreadBeats(ThreadId("other"), listOf("Again"))))
        assertNull(fresh.progress(2, e.ops, 1, null))
    }

    @Test fun missingOriginAndOutOfOrderBatchCannotAdvance() {
        val e = Episode(false)
        val events = e.events()
        val index = e.index(5)
        assertFalse(index.append(5, e.ops, events + events))
        assertEquals(None, index.project(5, e.ops, 3, 3))
        val skipped = events[1]
        val unknown = Emit.ItemAdded(skipped.context, skipped.item, pc = null)
        assertTrue(index.append(5, e.ops, listOf(events.first(), unknown, events.last())))
        assertEquals(index.project(5, e.ops, 1, 1), index.project(5, e.ops, 2, 2))
        assertNull(index.progress(5, e.ops, 1, ThreadBeats(thread, listOf("Again"))))
    }

    @Test fun replacementRejectsOldSelectorBeforeEqualDecoyOpens() {
        val old = Episode(false)
        val fresh = Episode(true)
        val wrong = StreamPlayback(5, fresh.ops, old.selector())
        assertFalse(wrong.append(5, fresh.ops, fresh.events()))
        assertEquals(None, wrong.project(5, fresh.ops, 2, 2))
        val correct = fresh.index(5)
        assertTrue(correct.append(5, fresh.ops, fresh.events()))
        assertEquals(None, correct.project(5, fresh.ops, 2, 2))
        assertTrue(correct.project(5, fresh.ops, 3, 3) is Live)
    }

    @Test fun noSceneEvidenceUntilSecondRowAtSamePc() {
        val e = Episode(false, scene = true)
        val events = e.events()
        val index = e.index(1)
        val pc = assertNotNull(events[2].pc)
        assertEquals(pc, events[3].pc)
        assertTrue(index.append(1, e.ops, events))
        val before = index.project(1, e.ops, 2, 2)
        assertTrue(before is Live && before.viewers == 51L && before.effect == null)
        assertEquals(before, index.project(1, e.ops, 3, 3))
        assertEquals(before.copy(viewers = 333L, reactions = "☀", effect = Cut), index.project(1, e.ops, 4, 4))
        val away = index.project(1, e.ops, 3, 3, awayItem = pc)
        assertEquals(Ended("s", assertNotNull(events[2].item.at)), away)
    }

    @Test fun forwardedCaptionHasNoTransientBeats() {
        val e = Episode(false)
        val index = e.index(1)
        val rows = e.events()
        val row = rows[1]
        val narration = row.item as Item.Narration
        val forwarded = Item.Narration(2, narration.at, narration.beats, 3)
        assertTrue(index.append(1, e.ops, listOf(rows.first(), Emit.ItemAdded(row.context, forwarded, row.pc))))
        assertNull(index.progress(1, e.ops, 1, ThreadBeats(thread, listOf("Again"))))
        val complete = index.project(1, e.ops, 2, 2)
        assertTrue(complete is Live && complete.caption == narration.beats)
    }
}

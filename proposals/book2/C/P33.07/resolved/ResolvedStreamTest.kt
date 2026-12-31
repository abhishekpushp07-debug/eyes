package studio.script.compiler.bind

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.lower.emitEvents
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.TimeResolver
import studio.script.compiler.sem.EventGrammar
import studio.script.model.AppDef
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect.Cut

class ResolvedStreamTest {
    private val app = AppId("feed")
    private val apps = listOf(AppDef(app, "stream", "Frame"))
    private val grammar = EventGrammar(apps)
    private val words = StreamWords("viewers", "chat")
    private val ref = SourceRef("synthetic.bind.toml", 2)
    private val open = """event("08:02 · Frame")"""
    private val caption = """event("08:03 · Again")"""
    private val original = listOf("08:02 · Frame · 48 viewers", "08:03 · Again · chat \"☆\"")
    private val reflow = listOf("08:00 · Frame · 48 viewers", "08:01 · Again · chat \"☆\"") + original

    private inner class Episode(lines: List<String>) {
        val items = lines.mapIndexed { i, text -> Item.Event(text, SourceRef("synthetic", 10 * (i + 1), 3)) }
        val ast = EpisodeAst(1, "Test", StoryDate(2026, 1, 1), "", items)
        val times = assertNotNull(TimeResolver.resolve(ast, grammar::classify).getOrNull())
        val contexts = items.associate { it.ref to if ("Frame" in it.text) Context.InApp(app) else Context.InScene }
        val anchors = Anchors(items, times, contexts)
        val emitted = emitEvents(items, times, contexts, grammar)
        val ops = emitted.first
        val refs = emitted.second.refs

        fun bind(
            source: List<Op> = ops,
            map: List<SourceRef> = refs,
            opening: String = open,
            text: String = caption,
        ) = bindResolvedStream(
            "s", app, apps, source, OpSourceMap(map), words, grammar, anchors, ref,
            opening, setOf(text), mapOf(text to listOf(Cut)), text,
        )
    }

    @Test fun rebindAfterInsertingEqualBodies() {
        val old = Episode(original)
        val now = Episode(reflow)
        fun originalPc(key: String): Int {
            val target = assertNotNull(old.anchors.at(key, ref).getOrNull())
            return old.ops.indices.single { old.refs[it] == target.ref && old.ops[it] !is Op.Enter }
        }
        val start = originalPc(open)
        val beat = originalPc(caption)
        assertEquals(listOf(1, 3), listOf(start, beat))
        assertEquals(now.items.flatMap { listOf(it.ref, it.ref) }, now.refs)
        assertEquals(now.ops[1].streamItem(apps), now.ops[5].streamItem(apps))
        assertEquals(now.ops[3].streamItem(apps), now.ops[7].streamItem(apps))
        val stream = if (java.lang.Boolean.getBoolean("replayOriginalIndices")) {
            bindStream("s", app, apps, now.ops, words, start, setOf(beat), mapOf(beat to listOf(Cut)), beat).getOrThrow()
        } else assertNotNull(now.bind().getOrNull())
        assertEquals(listOf(
            StreamCue(5, Open), StreamCue(5, Count), StreamCue(7, Caption),
            StreamCue(7, Reaction), StreamCue(7, Effect, Cut), StreamCue(7, End),
        ), stream.cues)
        assertEquals(Stated(1, "☆"), words.reaction(now.ops[7].streamItem(apps)))
        val decoys = listOf(StreamStep(1, 0), StreamStep(3, 1))
        assertNull(stream.report(decoys))
        val path = decoys + listOf(StreamStep(5, 2), StreamStep(7, 3))
        assertEquals(path.drop(2), assertNotNull(stream.report(path)).window.map { it.step })
    }

    @Test fun preserveLookupFailures() {
        val duplicate = Episode(original + original.last())
        val ambiguity = duplicate.bind().problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, ambiguity.code)
        assertEquals(ref, ambiguity.ref)
        val miss = Episode(original).bind(opening = """event("08:59")""").problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, miss.code)
        assertEquals(ref, miss.ref)
        for (bad in listOf("event(\"08:02", """event("")""")) {
            assertEquals(ProblemCode.BIND_INVALID, Episode(original).bind(opening = bad).problemsOrEmpty().single().code)
        }
    }

    @Test fun refuseStaleOrMalformedEmission() {
        val e = Episode(reflow)
        fun rejected(result: Outcome<*>) {
            val problem = result.problemsOrEmpty().single()
            assertEquals(ref, problem.ref)
            assertEquals("VERIFY_STREAM_ITEM", problem.message)
        }
        val oldContexts = e.items.associate { it.ref to Context.InApp(app) }
        val (oldOps, oldMap) = emitEvents(e.items, e.times, oldContexts, grammar)
        rejected(e.bind(oldOps, oldMap.refs))
        val current = Episode(listOf("08:00 · Frame intro") + reflow.drop(1))
        val former = Episode(listOf("08:00 · You are at Hall · Intro") + reflow.drop(1))
        check(former.ops[1] is Op.Scene && current.ops[1] is Op.Narrate)
        assertNotNull(current.bind().getOrNull())
        rejected(current.bind(former.ops, former.refs))
        rejected(e.bind(e.ops.takeLast(4), e.refs.takeLast(4)))
        rejected(e.bind(map = e.refs.drop(1)))
        rejected(e.bind(map = e.refs.toMutableList().apply { this[5] = this[1] }))
        rejected(e.bind(map = e.refs.drop(4) + e.refs.take(4)))
        rejected(e.bind(map = e.refs.map { if (it.line == 30) it.copy(column = 4) else it }))
        rejected(e.bind(e.ops + e.ops.last(), e.refs + e.refs.last()))
        rejected(e.bind(e.ops.dropLast(1), e.refs.dropLast(1)))
        rejected(e.bind(e.ops.drop(4) + e.ops.take(4)))
        val caption = e.ops.last() as Op.Narrate
        rejected(e.bind(e.ops.dropLast(1) + Op.Narrate(listOf("Replacement"), caption.at)))
    }
}

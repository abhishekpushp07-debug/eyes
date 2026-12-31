package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.lower.toIr
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Narration
import studio.script.model.AppDef
import studio.script.model.StreamDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.StreamEffect
import studio.script.model.ir.SysEvent

/** Resolve event anchors against this episode and its current lowering, before projecting any cue. */
internal fun bindResolvedStream(
    id: String,
    app: AppId,
    apps: List<AppDef>,
    ops: List<Op>,
    sources: OpSourceMap,
    words: StreamWords,
    grammar: EventGrammar,
    anchors: Anchors,
    ref: SourceRef,
    open: String,
    captions: Set<String>,
    effects: Map<String, List<StreamEffect>>,
    end: String? = null,
): Outcome<StreamDef> {
    fun fail(message: String) = Outcome.Err(listOf(invalid(ref, message)))
    val refs = sources.refs
    if (refs.size != ops.size) return fail("VERIFY_STREAM_ITEM")
    val positions = anchors.items.mapIndexed { index, item -> item.ref to index }.toMap()
    if (positions.size != anchors.items.size) return fail("VERIFY_STREAM_ITEM")
    val payload = mutableMapOf<SourceRef, Int>()
    val narration = Narration()
    var previous = -1
    var entered: OpContext? = null
    val branched = anchors.items.any { it is Item.BranchOpen }
    for ((pc, source) in refs.withIndex()) {
        val index = positions[source] ?: return fail("VERIFY_STREAM_ITEM")
        if (index < previous) return fail("VERIFY_STREAM_ITEM")
        previous = index
        // Lowering may emit Enter before the event, with exactly the same source ref.
        val op = ops[pc]
        if (op is Op.Enter) {
            if (refs.getOrNull(pc + 1) != source || ops[pc + 1] is Op.Enter) return fail("VERIFY_STREAM_ITEM")
            if (!branched && entered == op.context) return fail("VERIFY_STREAM_ITEM")
            entered = op.context
            continue
        }
        if (payload.put(source, pc) != null) return fail("VERIFY_STREAM_ITEM")
        val item = anchors.items[index] as? Item.Event ?: continue
        val at = anchors.tree.resolved.times[item.ref] ?: return fail("VERIFY_STREAM_ITEM")
        val event = grammar.classify(item.text)
        if (event.clock != null && event.clock != at.clock) return fail("VERIFY_STREAM_ITEM")
        val context = anchors.tree.resolved.contexts[source] ?: return fail("VERIFY_STREAM_ITEM")
        val expected = if (event.kind == EventKinds.LOCATION) OpContext.InScene else context.toIr()
        if (entered != expected) return fail("VERIFY_STREAM_ITEM")
        val matches = when (event.kind) {
            EventKinds.NARRATION -> op is Op.Narrate && op.at == at && op.beats == narration.read(event).beats
            EventKinds.LOCATION -> {
                val scene = narration.read(event)
                op is Op.Scene && op.at == at && op.beats == scene.beats && op.place == scene.place
            }
            else -> op == Op.Sys(SysEvent(event.kind, event.fields), at)
        }
        if (!matches) return fail("VERIFY_STREAM_ITEM")
    }

    // New events may fill blank lines without moving a previously resolved anchor.
    if (anchors.items.any { it is Item.Event && it.ref !in payload }) return fail("VERIFY_STREAM_ITEM")
    val pcs = mutableMapOf<String, Int>()
    for (key in captions + effects.keys + open + listOfNotNull(end)) {
        if (key.startsWith("event(") && (!key.startsWith("event(\"") || !key.endsWith("\")") ||
                key.removePrefix("event(\"").removeSuffix("\")").isBlank())) return fail("BIND_INVALID")
        val resolved = anchors.at(key, ref)
        if (resolved is Outcome.Err) return resolved
        val item = resolved.getOrNull() as? Item.Event
            ?: return fail(if (key in captions) "BIND_STREAM_CAPTION_KIND" else "VERIFY_STREAM_ITEM")
        val pc = payload[item.ref] ?: return fail("VERIFY_STREAM_ITEM")
        pcs[key] = pc
    }
    val boundCaptions = captions.mapTo(mutableSetOf(), pcs::getValue)
    val boundEffects = effects.mapKeys { pcs.getValue(it.key) }
    if (boundCaptions.size != captions.size || boundEffects.size != effects.size) return fail("BIND_DUPLICATE_KEY")
    return bindStream(
        id, app, apps, ops, words, pcs.getValue(open), boundCaptions, boundEffects, end?.let(pcs::getValue),
    ).fold({ Outcome.Ok(it) }, { fail(it.message ?: "VERIFY_STREAM_ITEM") })
}

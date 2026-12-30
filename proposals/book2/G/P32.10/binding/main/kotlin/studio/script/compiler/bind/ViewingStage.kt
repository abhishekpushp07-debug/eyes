package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.script.model.ir.Op
import studio.script.model.ir.ViewKind
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.bind.WhileViewingBinding as V
import studio.script.model.ir.ViewKey

internal val viewingKeys = setOf("whileViewing", "settle", "fallback")

/** Resolve each anchor once against the lowering that produced order, sites and grants. */
internal fun readViewingStages(
    path: Path,
    order: DeliveryOrder,
    sites: Map<Int, V.Site>,
    grants: Map<ViewKey, Set<Int>>,
    resolve: (String) -> Int?,
): Outcome<V.Bound> = BindingFile.readWithViewing(path).flatMap { file ->
    val refs = mutableMapOf<Int, SourceRef>()
    val stages = mutableListOf<V.Stage>()
    for (block in file.blocks("stage")) {
        if (block.data.keys.none { it in viewingKeys }) continue
        fun reject(reason: String) = Outcome.Err(listOf(invalid(block.ref, "BIND_VIEWING_$reason")))
        fun text(key: String) = (block.data[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun seconds(key: String, default: Int): Int? {
            val raw = block.data[key] ?: return default
            return (raw as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        }
        val target = text("whileViewing") ?: return@flatMap reject("TARGET")
        val anchor = text("at")?.takeUnless { it.isBlank() } ?: return@flatMap reject("SITE")
        val pc = resolve(anchor) ?: return@flatMap reject("SITE")
        if (refs.put(pc, block.ref) != null) return@flatMap reject("DUPLICATE")
        val settle = seconds("settle", 2) ?: return@flatMap reject("SETTLE_RANGE")
        val fallback = seconds("fallback", 20) ?: return@flatMap reject("FALLBACK_RANGE")
        stages.add(V.Stage(pc, target, settle, fallback))
    }
    when (val result = V.bind(order, sites, grants, stages)) {
        is V.Bound -> Outcome.Ok(result)
        is V.Invalid -> Outcome.Err(listOf(invalid(refs.getValue(result.pc), result.code)))
    }
}

/** Main-program PCs only. Supply committed grants and guaranteed deliveries from the same lowering. */
internal fun readProgramViewingStages(
    path: Path,
    program: List<Op>,
    sites: Map<Int, V.Site>,
    deliveries: Set<Int>,
    committedPins: Set<Int>,
    otherAccess: Map<ViewKey, Set<Int>>,
    resolve: (String) -> Int?,
): Outcome<V.Bound> {
    fun bad() = Outcome.Err(listOf(invalid(SourceRef(path.fileName.toString(), 1), "BIND_VIEWING_PROGRAM")))
    // Both sides of a flag guard are possible. Never borrow an order from another lowering.
    val edges = program.mapIndexed { pc, op ->
        val next = pc + 1
        val target = when (op) {
            is Op.Jump -> op.to
            is Op.JumpUnless -> op.to
            else -> null
        }
        if (target != null && target !in next..program.lastIndex) return bad()
        when {
            op is Op.Lock && op.endsEpisode -> emptyList()
            op is Op.Jump -> listOf(op.to)
            op is Op.JumpUnless -> listOf(next, op.to)
            next in program.indices -> listOf(next)
            else -> emptyList()
        }
    }
    val order = DeliveryOrder.build(0, edges) ?: return bad()
    for (pc in deliveries) {
        val op = program.getOrNull(pc)
        if (op !is Op.Say && op !is Op.Sys && op !is Op.Narrate) return bad()
    }
    if (otherAccess.any { (key, pcs) -> key.kind == ViewKind.PIN || pcs.any { it !in program.indices } }) return bad()
    val pins = mutableMapOf<ViewKey, MutableSet<Int>>()
    for (pc in committedPins) {
        val grant = program.getOrNull(pc) as? Op.Grant ?: return bad()
        val id = PinId.of(grant.pin.value).getOrNull() ?: return bad()
        pins.getOrPut(ViewKey(ViewKind.PIN, id.value)) { mutableSetOf() }.add(pc)
    }
    val checked = sites.filterKeys { it in deliveries && order.reachable(it) }.mapValues { (pc, flags) ->
        flags.copy(first = flags.first || !order.grantedBefore(deliveries, pc))
    }
    return readViewingStages(path, order, checked, otherAccess + pins, resolve)
}

// Enter may share a source position with the delivery. A split message has no unique delivery.
private fun deliverySites(program: List<Op>, refs: List<SourceRef>): Map<SourceRef, Int?> =
    program.indices.filter { pc ->
        val op = program[pc]
        op is Op.Say || op is Op.Sys || op is Op.Narrate
    }.groupBy { refs[it] }.mapValues { it.value.singleOrNull() }

/** Resolve against main-timeline source refs before discarding any suppressible deliveries. */
internal fun readSourceViewingStages(
    path: Path,
    program: List<Op>,
    refs: List<SourceRef>,
    sites: Map<Int, V.Site>,
    deliveries: Set<Int>,
    committedPins: Set<Int>,
    otherAccess: Map<ViewKey, Set<Int>>,
    resolve: (String) -> SourceRef?,
): Outcome<V.Bound> {
    if (refs.size != program.size) {
        return Outcome.Err(listOf(invalid(SourceRef(path.fileName.toString(), 1), "BIND_VIEWING_PROGRAM")))
    }
    val items = deliverySites(program, refs)
    return readProgramViewingStages(path, program, sites, deliveries, committedPins, otherAccess) { anchor ->
        resolve(anchor)?.let { items[it] }
    }
}

private val messageAt = Regex("""message\(\s*([^,]+),\s*(?:(\d{1,2}[.:]\d\d),\s*)?"(.+)"\s*\)""")
private val eventAt = Regex("""event\("(.+)"\)""")

/** Resolve the authored item before checking emission. Archive messages may have no instruction. */
internal fun readAnchoredViewingStages(
    path: Path,
    anchors: Anchors,
    program: List<Op>,
    refs: List<SourceRef>,
    sites: Map<Int, V.Site>,
    deliveries: Set<Int>,
    committedPins: Set<Int>,
    otherAccess: Map<ViewKey, Set<Int>>,
): Outcome<V.Bound> {
    val emitted = program.indices.filter { program[it] is Op.Say }.mapNotNull { refs.getOrNull(it) }.toSet()
    return readSourceViewingStages(path, program, refs, sites, deliveries, committedPins, otherAccess) { raw ->
        val message = messageAt.matchEntire(raw)
        val item = when {
            message != null -> {
                val (thread, time, prefix) = message.destructured
                // An invalid clock otherwise compares equal to an untimed message.
                if (thread.isBlank() || prefix.isBlank()) return@readSourceViewingStages null
                if (time.isNotEmpty() && StoryClock.parse(time).getOrNull() == null) return@readSourceViewingStages null
                anchors.resolve(AnchorRef.Message(thread.trim(), time.ifEmpty { null }, prefix)).getOrNull()
            }
            eventAt.matchEntire(raw)?.groupValues?.get(1)?.isNotBlank() == true ->
                anchors.at(raw, SourceRef(path.fileName.toString(), 1)).getOrNull()
            else -> null
        }
        when (item) {
            is Item.Message -> item.ref.takeIf { it in emitted }
            is Item.Event -> item.ref.takeUnless { it in emitted }
            else -> null
        }
    }
}

/** Only credit guaranteed source items that lowered to one immediate delivery. */
internal fun LoweredEpisode.readViewingStages(
    path: Path,
    anchors: Anchors,
    sites: Map<Int, V.Site>,
    guaranteed: Set<SourceRef>,
    committedPins: Set<Int>,
    otherAccess: Map<ViewKey, Set<Int>>,
): Outcome<V.Bound> {
    val ops = pack.ops
    val refs = sources.refs
    if (ops.size != refs.size) {
        return Outcome.Err(listOf(invalid(SourceRef(path.fileName.toString(), 1), "BIND_VIEWING_PROGRAM")))
    }
    val items = deliverySites(ops, refs)
    val deliveries = guaranteed.mapNotNullTo(mutableSetOf()) { ref ->
        items[ref]?.takeUnless { (ops[it] as? Op.Say)?.meta?.delayedStoryMinutes != null }
    }
    return readAnchoredViewingStages(path, anchors, ops, refs, sites, deliveries, committedPins, otherAccess)
}

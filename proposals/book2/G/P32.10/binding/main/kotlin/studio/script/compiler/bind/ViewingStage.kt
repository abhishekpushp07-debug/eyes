package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.script.model.ir.Op
import studio.script.model.ir.ViewKind
import studio.kernel.SourceRef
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
    // Lowering.emit may append Enter and a delivery with the very same source position.
    val items = program.indices.filter { pc ->
        val op = program[pc]
        op is Op.Say || op is Op.Sys || op is Op.Narrate
    }.groupBy { refs[it] }
    return readProgramViewingStages(path, program, sites, deliveries, committedPins, otherAccess) { anchor ->
        resolve(anchor)?.let { items[it]?.singleOrNull() }
    }
}

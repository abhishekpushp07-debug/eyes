package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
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

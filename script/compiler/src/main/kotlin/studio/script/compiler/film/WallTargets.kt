package studio.script.compiler.film

import studio.kernel.AssetId
import studio.script.compiler.bind.TargetCall
import studio.script.model.ir.Target

private const val NAMES = 2

/** Answers on a camera wall of this episode. A hole is a `span` with the wall for its lane, a way a `sequence` of cameras. */
internal object WallTargets {
    fun camera(call: TargetCall): Target? {
        val cameras = call.row("wall")?.children("cameras") ?: return null
        val name = call.parts.last()
        if (call.parts.size != NAMES || cameras.none { it["id"] == name }) return null
        return AssetId.of(call.parts.first()).getOrNull()?.let { Target.Hotspot(it, name) }
    }
}

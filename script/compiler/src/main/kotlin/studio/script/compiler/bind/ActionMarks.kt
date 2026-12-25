package studio.script.compiler.bind

import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.OpContext

/** The resolved speech mode and event context are known only at lowering time. */
internal fun OptionBinding.actionGlyph(
    speech: String?,
    ref: SourceRef,
    problems: MutableList<Problem>,
): ActionGlyph? {
    if (glyph == null || speech == null) return glyph
    problems.add(invalid(ref, "An action glyph requires a silent option"))
    return null
}

internal fun Overrides.forwardedCount(
    ref: SourceRef,
    kind: String,
    context: OpContext?,
    problems: MutableList<Problem>,
): Int? {
    val block = stage[ref]?.block ?: return null
    val count = block["forwardedCount"] ?: return null
    if (kind == EventKinds.NARRATION && context is OpContext.InThread) return count.toInt()
    problems.add(invalid(block.ref, "Bind forwardedCount to narration inside a chat"))
    return null
}

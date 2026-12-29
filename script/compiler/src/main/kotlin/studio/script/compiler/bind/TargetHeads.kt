package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.SourceRef
import studio.script.model.ir.Target

private const val TOP = 0
private const val MAX_DEPTH = 16

/**
 * Every answer a binding can name, by the word before its bracket. A new answer is one entry here and one function
 * from [TargetCall] to its target, in a file of its own. A function returns null for words it cannot use.
 */
internal object TargetHeads {
    val all: Map<String, (TargetCall) -> Target?> =
        mapOf(
            "sequence" to PhoneTargets::sequence,
            "against" to PhoneTargets::against,
            "message" to PhoneTargets::message,
            "text" to PhoneTargets::text,
            "hotspot" to PhoneTargets::hotspot,
            "time" to PhoneTargets::time,
            "pin" to PhoneTargets::pin,
            "info" to PhoneTargets::info,
            "thread" to PhoneTargets::thread,
            "app" to PhoneTargets::app,
            "file" to PhoneTargets::file,
            "line" to PhoneTargets::line,
            "row" to PhoneTargets::row,
            "side" to SoundTargets::side,
            "recording" to SoundTargets::recording,
        )
}

/** What the season and this episode declare, for a head to look its words up in. */
internal class TargetScope(
    val anchors: Anchors,
    val file: BindingFile,
    val apps: Set<AppId>,
) {
    fun target(
        raw: String,
        ref: SourceRef,
        depth: Int = TOP,
    ): Target? {
        if (depth > MAX_DEPTH || !raw.endsWith(')')) return null
        val head = TargetHeads.all[raw.substringBefore('(')] ?: return null
        return head(TargetCall(raw, ref, this, depth))
    }
}

/** One written `head(arg)` with the line it stands on. */
internal class TargetCall(
    val raw: String,
    val ref: SourceRef,
    val scope: TargetScope,
    private val depth: Int,
) {
    val arg: String = raw.substringAfter('(').removeSuffix(")").trim()

    /** The arguments between top-level commas. Commas in quotes and inner brackets belong to their argument. */
    val parts: List<String> by lazy { splitArguments(arg) }

    fun nested(raw: String): Target? = scope.target(raw, ref, depth.inc())
}

private fun splitArguments(input: String): List<String> {
    var depth = TOP
    var start = input.indices.first
    var quote = false
    val parts = mutableListOf<String>()
    for ((i, c) in input.withIndex()) {
        if (c == '"') quote = !quote
        if (quote) continue
        when (c) {
            '(' -> {
                depth++
            }

            ')' -> {
                depth--
            }

            ',' -> {
                if (depth == TOP) {
                    parts.add(input.substring(start, i).trim())
                    start = i.inc()
                }
            }
        }
    }
    parts.add(input.substring(start).trim())
    return parts
}

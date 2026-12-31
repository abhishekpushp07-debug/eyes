package studio.script.compiler.bind

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.LockStageBinding.Kind
import studio.script.compiler.bind.LockStageBinding.Result
import studio.script.compiler.bind.LockStageBinding.Stage

internal enum class LockBoundary { CLEAR, REAL_TIME, DEADLINE, TERMINAL }

private val selector = Regex("""(event|outcome)\("([^"\r\n]+)"\)""")

private data class TargetBeat(val index: Int, val ref: SourceRef, val text: String, val kind: Kind)

/** Use the episode's grammar and post-reveal facts from its timeline. Missing facts never imply clearance. */
internal fun LockStageBinding.resolve(
    items: List<Item>,
    file: BindingFile,
    boundaries: Map<SourceRef, LockBoundary>,
    eventKind: (String) -> String?,
): Result<SourceRef> {
    val beats = mutableListOf<TargetBeat>()
    val refs = mutableListOf<SourceRef>()
    for ((index, item) in items.withIndex()) {
        refs.add(item.ref)
        when (item) {
            is Item.Event -> beats.add(TargetBeat(index, item.ref, item.text, Kind.NARRATION))
            is Item.Choice -> for (option in item.options) {
                refs.add(option.ref)
                beats.add(TargetBeat(index, option.ref, option.outcome, Kind.OUTCOME))
            }
            else -> Unit
        }
    }
    val last = items.indexOfLast {
        it !is Item.BranchClose && it !is Item.BranchOpen && it !is Item.ThreadSwitch && it !is Item.Note
    }
    val stages = mutableListOf<Stage<SourceRef>>()
    for (block in file.blocks("stage")) {
        fun reject(code: String) = Result(emptyMap<SourceRef, Long>(), code, block.ref)
        when (block["lock"]) {
            null, "false" -> if (block["settle"] == null) continue else return reject("BIND_LOCK_SETTLE")
            "true" -> Unit
            else -> return reject("BIND_LOCK_VALUE")
        }
        val match = selector.matchEntire(block["at"].orEmpty()) ?: return reject("BIND_ANCHOR_NOT_FOUND")
        val (name, prefix) = match.destructured
        val kind = if (name == "event") Kind.NARRATION else Kind.OUTCOME
        val hits = beats.filter { it.kind == kind && it.text.startsWith(prefix) }
        if (prefix.isBlank() || hits.isEmpty()) return reject("BIND_ANCHOR_NOT_FOUND")
        val beat = hits.singleOrNull() ?: return reject("BIND_ANCHOR_AMBIGUOUS")
        if (refs.count { it == beat.ref } != 1) return reject("BIND_ANCHOR_AMBIGUOUS")
        if (kind == Kind.NARRATION && eventKind(beat.text) != "narration") return reject("BIND_LOCK_KIND")
        if (beat.index >= last) return reject("BIND_LOCK_LAST")
        val boundary = boundaries[beat.ref] ?: return reject("BIND_LOCK_BOUNDARY")
        stages.add(
            Stage(
                beat.ref, kind, last = boundary == LockBoundary.TERMINAL,
                realTime = boundary == LockBoundary.REAL_TIME, deadline = boundary == LockBoundary.DEADLINE,
                read = block::get,
            ),
        )
    }
    return episode(stages)
}

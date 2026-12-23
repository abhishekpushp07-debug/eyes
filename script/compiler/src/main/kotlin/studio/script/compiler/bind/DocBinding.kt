package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.kernel.ThreadId

public data class DocBinding(
    val kind: String,
    val id: String,
    val block: BindingBlock,
) {
    public companion object {
        private fun validLog(block: BindingBlock): Boolean =
            block.children("rows").isNotEmpty() &&
                block.children("rows").all {
                    StoryClock.parse(it["time"].orEmpty()).getOrNull() != null && it["text"] != null
                }

        private fun valid(
            anchors: Anchors,
            kind: String,
            id: String,
            block: BindingBlock,
        ): Boolean =
            when (kind) {
                "doc" -> {
                    !block["template"].isNullOrBlank() &&
                        (block.strings("pages").isNotEmpty() || anchors.directory?.documents?.contains(id) == true)
                }

                "log" -> {
                    validLog(block)
                }

                "info" -> {
                    ThreadId(id) in anchors.tree.resolved.threads.threads &&
                        block.children("members").all {
                            it["name"] != null && it["removed"] != null
                        }
                }

                else -> {
                    false
                }
            }

        public fun read(
            anchors: Anchors,
            kind: String,
            block: BindingBlock,
        ): Outcome<DocBinding> {
            val name = if (kind == "info") "thread" else "id"
            val id = block[name].orEmpty()
            if (id.isEmpty() ||
                !valid(anchors, kind, id, block)
            ) {
                return Outcome.Err(listOf(invalid(block.ref, "Invalid $kind entry")))
            }
            val result = DocBinding(kind, id, block)
            val key = block["pin"] ?: return Outcome.Ok(result)
            val pin =
                anchors.tree.pins.pins[PinId(key)]
                    ?.pin
                    ?: return Outcome.Err(listOf(invalid(block.ref, "Missing document pin $key")))
            val text = block["text"] ?: block.strings("pages").joinToString("\n")
            if (text.isEmpty() || text == pin.description) return Outcome.Ok(result)
            val code = ProblemCode.BIND_DOCUMENT_MISMATCH
            return Outcome.Ok(result, listOf(Problem(code, Severity.WARNING, "Check text against pin $key", block.ref)))
        }
    }
}

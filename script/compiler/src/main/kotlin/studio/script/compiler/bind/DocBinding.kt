package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import java.time.Month

public data class DocBinding(
    val kind: String,
    val id: String,
    val block: BindingBlock,
) {
    /** Bind syntax here, then resolve contact ids against the title cast at emission. */
    internal val info = if (kind == "info") block.infoLayout() else null

    internal fun validInfo(threads: Set<ThreadId>): Boolean {
        if (id != block["thread"] || ThreadId(id) !in threads) return false
        if (block.typedInfo()) return info != null
        return block["created"]?.let(::validDate) != false &&
            block.children("members").all {
                it["name"] != null && validRemoval(it["removed"].orEmpty())
            }
    }

    public companion object {
        private const val ABBREVIATION = 3

        /** A register that a person kept by hand. Without the word it is the printed list of a machine. */
        private const val BOOK = "book"

        private fun validDate(value: String): Boolean {
            val name = value.substringAfter(' ').substringBefore(' ')
            val full = Month.entries.find { it.name.equals(name, ignoreCase = true) }
            val date = if (full == null) value else value.replace(" $name ", " ${name.take(ABBREVIATION)} ")
            return StoryDate.parse(date).getOrNull() != null
        }

        private fun validRemoval(value: String): Boolean =
            StoryClock.parse(value.substringAfterLast(' ')).getOrNull() != null &&
                (' ' !in value || validDate(value.substringBeforeLast(' ')))

        private fun validLog(block: BindingBlock): Boolean =
            FileContent.Log.Table
                .read(block.data)
                ?.rows
                ?.isNotEmpty() == true

        private fun valid(
            anchors: Anchors,
            document: DocBinding,
        ): Boolean {
            val block = document.block
            return when (document.kind) {
                "doc" -> {
                    val file = anchors.directory?.documents?.contains(document.id) == true
                    !block["template"].isNullOrBlank() && (block.strings("pages").isNotEmpty() || file)
                }

                "log" -> {
                    validLog(block)
                }

                "info" -> {
                    document.validInfo(anchors.tree.resolved.threads.threads.keys)
                }

                else -> {
                    false
                }
            }
        }

        private fun fault(
            anchors: Anchors,
            document: DocBinding,
        ): String? =
            when {
                document.kind == "log" && (document.block["form"] ?: BOOK) != BOOK -> "form is \"$BOOK\" or is left out"
                document.id.isBlank() || !valid(anchors, document) -> "Invalid ${document.kind} entry"
                else -> null
            }

        public fun read(
            anchors: Anchors,
            kind: String,
            block: BindingBlock,
        ): Outcome<DocBinding> {
            val name = if (kind == "info") "thread" else "id"
            val id = block[name].orEmpty()
            val result = DocBinding(kind, id, block)
            fault(anchors, result)?.let { return Outcome.Err(listOf(invalid(block.ref, it))) }
            val key = block["pin"] ?: return Outcome.Ok(result)
            val pin =
                anchors.tree.pins.pins[PinId(key)]
                    ?.pin
                    ?: return Outcome.Err(listOf(invalid(block.ref, "Missing document pin $key")))
            val text = block["text"] ?: block["description"] ?: block.strings("pages").joinToString("\n")
            if (text.isEmpty() || text == pin.description) return Outcome.Ok(result)
            val code = ProblemCode.BIND_DOCUMENT_MISMATCH
            return Outcome.Ok(result, listOf(Problem(code, Severity.WARNING, "Check text against pin $key", block.ref)))
        }
    }
}

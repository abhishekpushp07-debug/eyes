package studio.script.compiler.bind

import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context

/** The shortest words that lead back to a line of the script. The reader of the bindings itself says which do. */
internal class ShortWords(
    private val anchors: Anchors,
) {
    /** Null for a line no words can tell from another one. */
    fun of(item: Item): String? = all(item).firstOrNull()

    /** All that lead back to it, the shortest first. */
    fun all(item: Item): Sequence<String> = tries(item).filter { anchors.at(it, item.ref).getOrNull() == item }

    fun option(
        question: Item.Choice,
        index: Int,
    ): String? =
        question.options[index].label.starts().firstOrNull { start ->
            question.options.indices.singleOrNull { question.options[it].label.startsWith(start) } == index
        }

    private fun tries(item: Item): Sequence<String> =
        when (item) {
            is Item.Choice -> item.prompt.starts()
            is Item.Pin -> sequenceOf("pin(${item.id.value})")
            is Item.Event -> item.text.starts().map { "event(\"$it\")" }
            is Item.Message -> message(item)
            else -> emptySequence()
        }

    /** The clock joins in only when no words are enough without it, and the phone only when two phones could be meant. */
    private fun message(item: Item.Message): Sequence<String> {
        val thread = anchors.tree.resolved.contexts[item.ref] as? Context.InThread ?: return emptySequence()
        val starts = item.text.starts()
        return names(thread.id).asSequence().flatMap { name ->
            starts.map { "message($name, \"$it\")" } + starts.map { "message($name, ${item.time}, \"$it\")" }
        }
    }

    /** The writer says `nora` where the conversation is `tess-nora`, on Tess' phone. */
    private fun names(thread: ThreadId): List<String> {
        val phone =
            anchors.tree.resolved.threads.threads[thread]
                ?.written
                ?.substringBefore('/', "")
                .orEmpty()
        return listOf(thread.value.removePrefix("$phone-"), thread.value).distinct()
    }

    /** One word, two words and so on to the whole text. */
    private fun String.starts(): Sequence<String> =
        (indices.asSequence().filter { this[it] == ' ' }.map(::take) + this).filter(String::isNotBlank)
}

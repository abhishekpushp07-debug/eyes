package studio.script.compiler.sem

import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.resolve.Context
import studio.script.model.Vocab

public sealed interface Present {
    public data object Proof : Present

    public data class Tool(
        val kind: String,
    ) : Present

    public data object Card : Present

    public data object Reply : Present

    public companion object {
        public fun infer(
            choice: Item.Choice,
            context: Context,
            vocab: Vocab,
        ): Present {
            if (choice.options.any { it.kind == OptionKind.PIN }) return Proof
            vocab.toolFor(choice.prompt)?.let { return Tool(it) }
            if (context !is Context.InThread) return Card
            if (choice.prompt in vocab.replyPrompts) return Reply
            val spoken =
                choice.options.isNotEmpty() &&
                    choice.options.all {
                        if (vocab.quotedSpeech) speech(it.label) != null else soundsSpoken(it.label, vocab)
                    }
            return if (spoken) Reply else Card
        }
    }
}

private val quotation = Regex(": \"([^\"]+)\"")

private val wholeQuotation = Regex("\"([^\"]+)\"")

/** The words of an answer that stands wholly in double quotes. */
internal fun speech(label: String): String? = wholeQuotation.matchEntire(label.trim())?.groupValues?.last()

private fun soundsSpoken(
    label: String,
    vocab: Vocab,
): Boolean = quotedLine(label) != null || looksSpoken(label, vocab)

internal fun quotedLine(label: String): String? = quotation.find(label)?.groupValues?.last()

internal fun looksSpoken(
    label: String,
    vocab: Vocab,
): Boolean {
    val tokens = Fold.tokens(label)
    return tokens.count { it in vocab.saidWords } > tokens.count { it in vocab.actionWords }
}

/** The interaction register follows authored thread and app switches, even during scene narration. */
public object ChoiceContext {
    public fun resolve(
        episode: EpisodeAst,
        contexts: Map<SourceRef, Context>,
    ): Map<SourceRef, Context> =
        buildMap {
            var current: Context = Context.InScene
            for (item in episode.items) {
                val location = contexts[item.ref]
                // A named event belongs to one chat without switching the rest of the scene.
                if (item is Item.Event && location is Context.InThread) continue
                if (location != null && (location != Context.InScene || item.closesChats())) current = location
                if (item is Item.Choice) put(item.ref, current)
            }
        }

    /** What was open on one phone is not open on the next, so a question there stands in the scene until a heading comes. */
    private fun Item.closesChats(): Boolean =
        this is Item.BranchClose || (this is Item.Note && NoteWord.PHONE.opens(text.trim()))
}

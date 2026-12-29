package studio.script.compiler.sem

import studio.script.compiler.resolve.Context
import studio.script.model.Vocab

public sealed interface SayMode {
    public data class Quoted(
        val text: String,
    ) : SayMode

    public data object Label : SayMode

    public data object None : SayMode

    public companion object {
        public fun infer(
            label: String,
            present: Present,
            context: Context,
            vocab: Vocab,
        ): SayMode {
            // Under a proof or a tool an answer is a thing pointed at, and its quotes belong to somebody else.
            if (present == Present.Proof || present is Present.Tool) return None
            if (vocab.quotedSpeech) return speech(label)?.let(::Quoted) ?: None
            if (context !is Context.InThread) return None
            quotedLine(label)?.let { return Quoted(it) }
            return if (present == Present.Reply || looksSpoken(label, vocab)) Label else None
        }
    }
}

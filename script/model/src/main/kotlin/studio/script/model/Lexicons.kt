package studio.script.model

import studio.kernel.Checked
import studio.kernel.Lexicon
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef

/** Engine-owned key names stay independent of each title's visible labels. */
public object LexKeys {
    public const val CHAT_TYPING: String = "chat.typing"
    public const val CHAT_LAST_SEEN: String = "chat.lastSeen"
    public const val CHAT_ONLINE: String = "chat.online"
    public const val CHAT_DELETED: String = "chat.deleted"
    public const val EVIDENCE_TITLE: String = "evidence.title"
    public const val PROOF_BRUSHOFF_DEFAULT: String = "proof.brushoff.default"
    public const val PROOF_EXHAUSTED_DEFAULT: String = "proof.exhausted.default"
    public const val TOOL_MISS_DEFAULT: String = "tool.miss.default"
    public const val LEDGER_COMMIT: String = "ledger.commit"
}

public object Lexicons {
    private val english =
        mapOf(
            LexKeys.CHAT_TYPING to "typing…",
            LexKeys.CHAT_LAST_SEEN to "last seen {when}",
            LexKeys.CHAT_ONLINE to "online",
            LexKeys.CHAT_DELETED to "This message was deleted",
            LexKeys.EVIDENCE_TITLE to "Evidence",
            LexKeys.PROOF_BRUSHOFF_DEFAULT to "I can’t help with that.",
            LexKeys.PROOF_EXHAUSTED_DEFAULT to "No more replies.",
            LexKeys.TOOL_MISS_DEFAULT to "No matches found.",
            LexKeys.LEDGER_COMMIT to "Commit",
        )

    public val defaults: Lexicon = Lexicon(english)

    /** Retain unfamiliar entries for forward compatibility, with a spelling suggestion for the writer. */
    public fun layered(
        overrides: Map<String, String>,
        source: (String) -> SourceRef? = { null },
    ): Checked<Lexicon> {
        val warnings =
            (overrides.keys - english.keys).map { key ->
                Problem(
                    ProblemCode.SEMANTIC_LEXICON_KEY_UNKNOWN,
                    Severity.WARNING,
                    "Unknown lexicon key '$key'. Did you mean '${nearestKey(key, english.keys)}'?",
                    source(key),
                )
            }
        return Checked(Lexicon.layered(defaults, Lexicon(overrides)), warnings)
    }
}

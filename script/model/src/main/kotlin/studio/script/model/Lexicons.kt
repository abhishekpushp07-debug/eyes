package studio.script.model

import studio.kernel.Checked
import studio.kernel.Lexicon
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef

/** Engine-owned key names stay independent of each title's visible labels. */
public object LexKeys {
    public const val PACING_NUMBERS: String = "pacing.numbers"
    public const val PACING_MINUTES: String = "pacing.minutes"
    public const val PACING_SECONDS: String = "pacing.seconds"
    public const val PACING_LATER: String = "pacing.later"
    public const val PACING_PASS: String = "pacing.pass"
    public const val PACING_SILENCE: String = "pacing.silence"
    public const val CHAT_TYPING: String = "chat.typing"
    public const val CHAT_LAST_SEEN: String = "chat.lastSeen"
    public const val CHAT_ONLINE: String = "chat.online"
    public const val CHAT_DELETED: String = "chat.deleted"
    public const val NOTICE_PHOTO: String = "notice.photo"
    public const val NOTICE_VOICE: String = "notice.voice"
    public const val NOTICE_DOCUMENT: String = "notice.document"
    public const val NOTICE_FORWARDED: String = "notice.forwarded"
    public const val NOTICE_SCREENSHOT: String = "notice.screenshot"
    public const val NOTICE_SCAN: String = "notice.scan"
    public const val NOTICE_VIDEO: String = "notice.video"
    public const val NOTICE_LOCATION: String = "notice.location"
    public const val NOTICE_MEDIA: String = "notice.media"
    public const val EVIDENCE_TITLE: String = "evidence.title"
    public const val PROOF_BRUSHOFF_DEFAULT: String = "proof.brushoff.default"
    public const val PROOF_EXHAUSTED_DEFAULT: String = "proof.exhausted.default"
    public const val TOOL_MISS_DEFAULT: String = "tool.miss.default"
    public const val HINT_DEFAULT: String = "hint.default"
    public const val LEDGER_COMMIT: String = "ledger.commit"
}

public object Lexicons {
    private val english =
        mapOf(
            LexKeys.PACING_NUMBERS to
                "one,two,three,four,five,six,seven,eight,nine,ten,eleven,twelve," +
                "thirteen,fourteen,fifteen,sixteen,seventeen,eighteen,nineteen," +
                "twenty,twenty one,twenty two,twenty three,twenty four,twenty five," +
                "twenty six,twenty seven,twenty eight,twenty nine,thirty," +
                "thirty one,thirty two,thirty three,thirty four,thirty five," +
                "thirty six,thirty seven,thirty eight,thirty nine,forty,forty one," +
                "forty two,forty three,forty four,forty five,forty six,forty seven," +
                "forty eight,forty nine,fifty,fifty one,fifty two,fifty three," +
                "fifty four,fifty five,fifty six,fifty seven,fifty eight," +
                "fifty nine,sixty",
            LexKeys.PACING_MINUTES to
                "minute,minutes",
            LexKeys.PACING_SECONDS to
                "second,seconds",
            LexKeys.PACING_LATER to
                "later",
            LexKeys.PACING_PASS to
                "pass,passes",
            LexKeys.PACING_SILENCE to
                "nothing for,nobody types for",
            LexKeys.CHAT_TYPING to "typing…",
            LexKeys.CHAT_LAST_SEEN to "last seen {when}",
            LexKeys.CHAT_ONLINE to "online",
            LexKeys.CHAT_DELETED to "This message was deleted",
            LexKeys.NOTICE_PHOTO to "Photo",
            LexKeys.NOTICE_VOICE to "Voice note · {length}",
            LexKeys.NOTICE_DOCUMENT to "Document · {name}",
            LexKeys.NOTICE_FORWARDED to "Forwarded messages · {count}",
            LexKeys.NOTICE_SCREENSHOT to "Screenshot",
            LexKeys.NOTICE_SCAN to "Scan",
            LexKeys.NOTICE_VIDEO to "Video",
            LexKeys.NOTICE_LOCATION to "Location",
            LexKeys.NOTICE_MEDIA to "Attachment",
            LexKeys.EVIDENCE_TITLE to "Evidence",
            LexKeys.PROOF_BRUSHOFF_DEFAULT to "I can’t help with that.",
            LexKeys.PROOF_EXHAUSTED_DEFAULT to "No more replies.",
            LexKeys.TOOL_MISS_DEFAULT to "No matches found.",
            LexKeys.HINT_DEFAULT to "Read the last messages again.",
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

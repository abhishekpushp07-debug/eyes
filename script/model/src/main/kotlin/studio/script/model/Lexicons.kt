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
    public const val EVIDENCE_SAVE: String = "evidence.save"
    public const val EVIDENCE_USE: String = "evidence.use"
    public const val EVIDENCE_SHOW_TO: String = "evidence.showTo"
    public const val EVIDENCE_SOURCE: String = "evidence.source"
    public const val EVIDENCE_SHOWN_TO: String = "evidence.shownTo"
    public const val EVIDENCE_ALREADY_SHOWN: String = "evidence.alreadyShown"
    public const val EVIDENCE_ATTACH: String = "evidence.attach"
    public const val EVIDENCE_PICKER_TITLE: String = "evidence.picker.title"
    public const val EVIDENCE_PICKER_SEARCH: String = "evidence.picker.search"
    public const val EVIDENCE_PICKER_COUNT: String = "evidence.picker.count"
    public const val EVIDENCE_SAVED: String = "evidence.saved"
    public const val EVIDENCE_LIMIT: String = "evidence.limit"
    public const val EVIDENCE_RENAME: String = "evidence.rename"
    public const val EVIDENCE_REMOVE: String = "evidence.remove"
    public const val EVIDENCE_MINE: String = "evidence.mine"
    public const val EVIDENCE_ALL: String = "evidence.all"
    public const val EVIDENCE_BY_EPISODE: String = "evidence.byEpisode"
    public const val EVIDENCE_BY_THREAD: String = "evidence.byThread"
    public const val EVIDENCE_RECENT: String = "evidence.recent"
    public const val EVIDENCE_EMPTY: String = "evidence.empty"
    public const val EVIDENCE_NO_MATCHES: String = "evidence.noMatches"
    public const val PROOF_NO_CHALLENGE: String = "proof.noChallenge"
    public const val PROOF_STRIP: String = "proof.strip"
    public const val DECISION_TITLE: String = "decision.title"
    public const val DECISION_SHOW_OPTIONS: String = "decision.showOptions"
    public const val DECISION_CONFIRM: String = "decision.confirm"
    public const val DECISION_TRIED: String = "decision.tried"
    public const val HINT_LINK: String = "hint.link"
    public const val HINT_TITLE: String = "hint.title"
    public const val HINT_NEXT: String = "hint.next"
    public const val HINT_REMAINING: String = "hint.remaining"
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
            LexKeys.EVIDENCE_SAVE to "Save as evidence",
            LexKeys.EVIDENCE_USE to "Use as answer",
            LexKeys.EVIDENCE_SHOW_TO to "Show to {name}",
            LexKeys.EVIDENCE_SOURCE to "Show source",
            LexKeys.EVIDENCE_SHOWN_TO to "Shown to",
            LexKeys.EVIDENCE_ALREADY_SHOWN to "Already shown",
            LexKeys.EVIDENCE_ATTACH to "Attach evidence",
            LexKeys.EVIDENCE_PICKER_TITLE to "Choose evidence",
            LexKeys.EVIDENCE_PICKER_SEARCH to "Search evidence",
            LexKeys.EVIDENCE_PICKER_COUNT to "Evidence items: {count}",
            LexKeys.EVIDENCE_SAVED to "Saved as evidence: {title}",
            LexKeys.EVIDENCE_LIMIT to "Remove a saved item before saving another.",
            LexKeys.EVIDENCE_RENAME to "Rename",
            LexKeys.EVIDENCE_REMOVE to "Remove",
            LexKeys.EVIDENCE_MINE to "Mine",
            LexKeys.EVIDENCE_ALL to "All",
            LexKeys.EVIDENCE_BY_EPISODE to "By episode",
            LexKeys.EVIDENCE_BY_THREAD to "By conversation",
            LexKeys.EVIDENCE_RECENT to "Recently viewed",
            LexKeys.EVIDENCE_EMPTY to "No evidence saved yet.",
            LexKeys.EVIDENCE_NO_MATCHES to "No matching evidence.",
            LexKeys.PROOF_NO_CHALLENGE to "Nothing to challenge here.",
            LexKeys.PROOF_STRIP to "Something here does not add up",
            LexKeys.DECISION_TITLE to "Options",
            LexKeys.DECISION_SHOW_OPTIONS to "Show options",
            LexKeys.DECISION_CONFIRM to "Confirm",
            LexKeys.DECISION_TRIED to "Already tried",
            LexKeys.HINT_LINK to "Need a nudge?",
            LexKeys.HINT_TITLE to "Hints",
            LexKeys.HINT_NEXT to "Show next hint",
            LexKeys.HINT_REMAINING to "Hints remaining: {count}",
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

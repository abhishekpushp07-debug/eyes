package studio.script.model

import studio.kernel.Checked
import studio.kernel.Lexicon
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef

public object Lexicons {
    // These defaults were part of the original story state. Keep that contract for existing saves.
    private val story =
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
            "chat.event.private" to "Private message",
            "chat.event.recorder.on" to "Recording started",
            "chat.event.recorder.off" to "Recording stopped",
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

    private val phone =
        mapOf(
            LexKeys.LIVE_PLACEHOLDER to "Message",
            LexKeys.LIVE_SEND to "Send",
            LexKeys.LIVE_FINISH to "Complete",
            LexKeys.SCENE_ADVANCE to "Continue",
            LexKeys.LIVE_MESSAGE to "Your message, {body}",
            LexKeys.LIVE_REPLY_ACTION to "Reply to this message",
            LexKeys.LIVE_QUOTE_DISMISS to "Dismiss quote",
            LexKeys.LIVE_BLOCK to "Block",
            LexKeys.LIVE_ADD to "Add",
            LexKeys.LIVE_TRAY_ONE to "Choose a reply, 1 option",
            LexKeys.LIVE_TRAY_COUNT to "Choose a reply, {count} options",
            LexKeys.LIVE_DISABLED to "Already said",
            LexKeys.LIVE_TYPING_ONE to "{name} is typing…",
            LexKeys.LIVE_TYPING_PAIR to "{first} and {second} are typing…",
            LexKeys.LIVE_MENU_SAVE to "Save as {evidence}",
            LexKeys.LIVE_MENU_USE to "Use as answer",
            LexKeys.LIVE_MENU_INFO to "Message info",
            LexKeys.LIVE_DRAFT_DELETED to "Typed, then deleted, {body}",
            LexKeys.LIVE_DRAFT_DELETED_AT to "{draft} · {time}",
            LexKeys.LIVE_INFO_TYPED to "Typed {date} · {time}",
            LexKeys.LIVE_INFO_SENT to "Sent {date} · {time}",
            LexKeys.LIVE_INFO_DELIVERED to "Delivered",
            LexKeys.LIVE_INFO_READ to "Read",
            LexKeys.LIVE_INFO_TAKEN to "Taken {date} · {time}",
            LexKeys.LIVE_INFO_FILE_SENT to "File sent {date} · {time}",
            LexKeys.LIVE_INFO_DEVICE to "Device · {device}",
            LexKeys.LIVE_DELAYED to "This message was typed at {typed} and sent at {sent}.",
            LexKeys.LIVE_FORWARDED to "Forwarded · {count}",
            LexKeys.LIVE_ANNOUNCE to "{sender} · {body}",
            LexKeys.CHAT_LINK_DISABLED to "Link, not available",
            LexKeys.CHAT_TODAY to "Today",
            LexKeys.CHAT_YESTERDAY to "Yesterday",
            LexKeys.CHAT_MEMBER_CREATED to "{actor} created the group",
            LexKeys.CHAT_MEMBER_ADDED to "{actor} added {target}",
            LexKeys.CHAT_MEMBER_ADDED_YOU to "{actor} added you",
            LexKeys.CHAT_MEMBER_REMOVED to "{actor} removed {target}",
            LexKeys.CHAT_MEMBER_LEFT to "{actor} left",
            LexKeys.CHAT_MEMBER_JOINED to "{actor} joined using the invite link",
            LexKeys.CHAT_FORWARDED to "Forwarded",
            LexKeys.CHAT_PHOTO to "Photo",
            LexKeys.CHAT_VIDEO to "Video",
            LexKeys.CHAT_VOICE to "Voice message",
            LexKeys.CHAT_AUDIO to "Audio",
            LexKeys.CHAT_DOCUMENT to "Document",
            LexKeys.CHAT_STICKER to "Sticker",
            LexKeys.CHAT_LOCATION to "Location",
            LexKeys.CHAT_CONTACT to "Contact",
            LexKeys.CHAT_NEW_MESSAGES to "{count} new messages",
            LexKeys.CHAT_LATEST to "Latest messages",
            LexKeys.CHAT_NEW_MESSAGE to "1 new message",
            LexKeys.CHAT_OLD to "{title} · old chat",
            LexKeys.CHAT_GROUP_PREVIEW to "{sender}: {preview}",
            LexKeys.CHAT_GROUP_CREATED to "Created by {actor} · {date}",
            LexKeys.CHAT_INFO to "Conversation info",
            LexKeys.CHAT_MORE to "Conversation options",
            LexKeys.CHAT_PINNED to "Pinned",
            LexKeys.CHAT_PIN_ENTRY to "📌 {entry}",
            LexKeys.CHAT_MEMBERS to "Members",
            LexKeys.CHAT_ADMIN to "{name} · admin",
            LexKeys.CHAT_YOU to "You",
            LexKeys.CHAT_PAST to "Past members",
            LexKeys.CHAT_ADDED_AT to "Added {when}",
            LexKeys.CHAT_REMOVED to "Removed",
            LexKeys.CHAT_REMOVED_AT to "Removed {when}",
            LexKeys.CHAT_COMMON to "Groups in common",
            LexKeys.CHAT_UNKNOWN to "Not in your contacts",
            LexKeys.CHAT_SHARED to "Shared media · {count}",
            LexKeys.CHAT_ABOUT to "About",
            LexKeys.CHAT_SEARCH to "Search conversations",
            LexKeys.CHAT_SEARCH_THREAD to "Search in this chat",
            LexKeys.CHAT_SEARCH_LATER to "Search is unavailable right now",
            LexKeys.CHAT_CALL_DISABLED to "Voice call unavailable",
            LexKeys.CALL_MISSED to "Missed voice call",
            LexKeys.CALL_MISSED_COUNT to "{count} missed voice calls",
            LexKeys.CALL_DIALING to "Calling…",
            LexKeys.CHAT_VIDEO_DISABLED to "Video call unavailable",
            LexKeys.CHAT_BACK to "Back",
            LexKeys.CHAT_DESCRIPTION to "{title}, {preview}, {count} unread",
            LexKeys.CHAT_DESCRIPTION_READ to "{title}, {preview}",
            LexKeys.CHAT_HEADING to "{title}, {subtitle}",
            LexKeys.CHAT_JOIN to "{left}, {right}",
            LexKeys.CHAT_TITLE to "Chats",
            LexKeys.CHAT_EARLIER to "{count} earlier messages",
            LexKeys.CHAT_EARLIER_MESSAGE to "Earlier message",
            LexKeys.CHAT_MESSAGES to "Messages",
            LexKeys.EVIDENCE_SAVE to "Save as evidence",
            LexKeys.ANSWER_WITH_ITEM to "Answer with this? {item}",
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
            LexKeys.PROOF_LEAVE to "Not now",
            LexKeys.DECISION_TITLE to "Options",
            LexKeys.DECISION_SHOW_OPTIONS to "Show options",
            LexKeys.DECISION_CONFIRM to "Confirm",
            LexKeys.DECISION_TRIED to "Already tried",
            LexKeys.HINT_LINK to "Need a nudge?",
            LexKeys.HINT_TITLE to "Hints",
            LexKeys.HINT_NEXT to "Show next hint",
            LexKeys.HINT_REMAINING to "Hints remaining: {count}",
            LexKeys.FILES_TITLE to "Files",
            LexKeys.FILES_SEARCH to "Search files",
            LexKeys.FILES_EMPTY to "Empty",
            LexKeys.FILES_LOG to "Log",
            LexKeys.FILES_ARCHIVE to "Old chat",
            LexKeys.FILES_META to "{kind} · {date}",
            LexKeys.FILES_PAGE to "{page} / {count}",
            LexKeys.FILES_ENTRY to "Entry",
            LexKeys.FILES_GAP to "Select gap after this row",
            LexKeys.CLOCK_CHOOSE to "Choose time",
            LexKeys.CLOCK_START to "Select as start",
            LexKeys.CLOCK_END to "Select as end",
            LexKeys.CLOCK_RANGE to "{start} – {end}",
            LexKeys.CLOCK_MINUTES to "min",
            LexKeys.CLOCK_ADJUST to "{delta} min",
            LexKeys.SEARCH_LABEL to "Search",
            LexKeys.SEARCH_MINIMIZE to "Minimize",
            LexKeys.SEARCH_RESTORE to "Resume search",
            LexKeys.SEARCH_EMPTY to "No matches",
            LexKeys.SEARCH_COUNT to "{count} results",
            LexKeys.SEARCH_COUNT_ONE to "1 result",
            LexKeys.SEARCH_TIME to "Time",
            LexKeys.SEARCH_CONVERSATION to "Conversation",
            LexKeys.SEARCH_KIND to "Kind",
            LexKeys.SEARCH_MESSAGE to "Message",
            LexKeys.SEARCH_MEDIA to "Media",
            LexKeys.SEARCH_FROM to "From",
            LexKeys.SEARCH_TO to "To",
            LexKeys.SEARCH_HANDLE to "{label}  {time}",
            LexKeys.COMPARE_CONFIRM to "Answer with this spot?",
            LexKeys.COMPARE_CHOOSE to "Choose an item",
            LexKeys.COMPARE_DETAILS to "Details",
            LexKeys.COMPARE_SWAP to "Swap",
            LexKeys.COMPARE_TEMPLATE to "Template",
            LexKeys.COMPARE_PAPER_SIZE to "Paper",
            LexKeys.COMPARE_PAPER_FACE to "Typeface",
            LexKeys.COMPARE_PAPER_NUMBERS to "Numbering",
            LexKeys.COMPARE_PAPER_MARGINS to "Margins",
            LexKeys.COMPARE_PAPER_EDGES to "Top {top}\nRight {right}\nBottom {bottom}\nLeft {left}",
            LexKeys.COMPARE_PAPER_SERIF to "Serif",
            LexKeys.COMPARE_PAPER_MONO to "Monospace",
            LexKeys.COMPARE_PAPER_NONE to "None",
            LexKeys.GUIDE_DIVIDER to "Drag the divider to compare.",
            LexKeys.GUIDE_CHIP to "Attach evidence to a slot.",
            LexKeys.GUIDE_RING to "Tap a mark on the clock.",
            LexKeys.GUIDE_SEARCH to "Type a word to search.",
            LexKeys.COMPARE_HOLD to "Hold for earlier",
            LexKeys.COMPARE_DIVIDER to "Picture divider",
            LexKeys.COMPARE_EARLIER to "Earlier",
            LexKeys.COMPARE_LATER to "Later",
            LexKeys.COMPARE_DESCRIBE_EARLIER to "Describe earlier",
            LexKeys.COMPARE_DESCRIBE_LATER to "Describe later",
            LexKeys.COMPARE_ELSEWHERE to "Somewhere else",
            LexKeys.COMPARE_PLACES to "Places you can choose",
            LexKeys.ORDER_EARLIER to "Move earlier",
            LexKeys.ORDER_LATER to "Move later",
            LexKeys.NOTEBOOK_PAGES to "Pages",
            LexKeys.NOTEBOOK_CARDS to "Cards",
            LexKeys.NOTEBOOK_EMPTY to "No signed pages yet.",
            LexKeys.LEDGER_BLANK to "Blank {index} of {count} · {word}",
            LexKeys.ARGUMENT_NUMBERED to "{index}. {text}",
            LexKeys.ARGUMENT_USE to "Use in argument",
        )

    private val presentation = phone + mediaWords
    private val english = story + presentation

    /** Retain title overrides and unknown vocabulary. New built-in interface labels live on the phone. */
    public fun storyWords(words: Map<String, String>): Map<String, String> =
        words.filterNot { (key, value) -> presentation[key] == value }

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

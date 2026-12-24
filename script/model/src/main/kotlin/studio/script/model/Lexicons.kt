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

    private val presentation =
        mapOf(
            LexKeys.LIVE_PLACEHOLDER to "Message",
            LexKeys.LIVE_SEND to "Send",
            LexKeys.LIVE_FINISH to "Complete",
            LexKeys.SCENE_ADVANCE to "Continue",
            LexKeys.LIVE_MESSAGE to "Your message, {body}",
            LexKeys.LIVE_REPLY_ACTION to "Reply to this message",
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
            LexKeys.LIVE_INFO_TYPED to "Typed {date} · {time}",
            LexKeys.LIVE_INFO_SENT to "Sent {date} · {time}",
            LexKeys.LIVE_INFO_DELIVERED to "Delivered {date} · {time}",
            LexKeys.LIVE_INFO_READ to "Read {date} · {time}",
            LexKeys.LIVE_INFO_TAKEN to "Taken {date} · {time}",
            LexKeys.LIVE_INFO_FILE_SENT to "File sent {date} · {time}",
            LexKeys.LIVE_INFO_DEVICE to "Device · {device}",
            LexKeys.LIVE_DELAYED to "Delayed · {count} · Typed {typed} · Sent {sent}",
            LexKeys.LIVE_FORWARDED to "Forwarded · {count}",
            LexKeys.LIVE_ANNOUNCE to "{sender} · {body}",
            LexKeys.MEDIA_BY_TIME to "{sender} · {time}",
            LexKeys.MEDIA_SAVE to "Save as evidence",
            LexKeys.MEDIA_SHOW_IN_CHAT to "Show in chat",
            LexKeys.MEDIA_SPOKEN to "Transcript. {text}",
            LexKeys.MEDIA_NO_TRANSCRIPT to "No transcript",
            LexKeys.MEDIA_FORWARD_LABEL to "↪  Forwarded",
            LexKeys.MEDIA_ONE_MESSAGE to "1 message",
            LexKeys.MEDIA_MESSAGES to "{count} messages",
            LexKeys.MEDIA_ONE_PAGE to "1 page",
            LexKeys.MEDIA_PAGES to "{count} pages",
            LexKeys.MEDIA_FILE_DETAIL to "▤  {pages} · {kind}",
            LexKeys.MEDIA_RIDE_SHARED to "🚘  Ride shared by {sender}",
            LexKeys.MEDIA_RIDE_UPDATE to "{time} · {status}",
            LexKeys.MEDIA_LOOP_BADGE to "↻ Loop",
            LexKeys.MEDIA_EMPTY to "No media",
            LexKeys.MEDIA_VOICE_NOTES to "Voice notes",
            LexKeys.MEDIA_DIFFERENCES to "Differences you can choose",
            LexKeys.MEDIA_PHOTO_ALT to "Photo from {sender}, {time}",
            LexKeys.MEDIA_PHOTOS to "{count} photos",
            LexKeys.MEDIA_SCREENSHOT to "Screenshot",
            LexKeys.MEDIA_SCAN to "Scan",
            LexKeys.MEDIA_VOICE_DURATION to "Voice note {duration}",
            LexKeys.MEDIA_DETAIL to "{label} {value}",
            LexKeys.MEDIA_FORWARD_COUNT to "{count} forwarded messages",
            LexKeys.MEDIA_FORWARD_SINGLE to "1 forwarded message",
            LexKeys.MEDIA_SEPARATOR to " · ",
            LexKeys.MEDIA_RIDE_STATUS to "Ride · {status}",
            LexKeys.MEDIA_VIDEO_LOOP to "Video loop",
            LexKeys.MEDIA_CAPTION to "{phrase} — {caption}",
            LexKeys.MEDIA_ATTACHMENT to "Attachment",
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
            LexKeys.CHAT_REMOVED_AT to "Removed {when}",
            LexKeys.CHAT_COMMON to "Groups in common",
            LexKeys.CHAT_UNKNOWN to "Not in your contacts",
            LexKeys.CHAT_SHARED to "Shared media · {count}",
            LexKeys.CHAT_ABOUT to "About",
            LexKeys.CHAT_SEARCH to "Search conversations",
            LexKeys.CHAT_SEARCH_THREAD to "Search in this chat",
            LexKeys.CHAT_SEARCH_LATER to "Search is unavailable right now",
            LexKeys.CHAT_CALL_DISABLED to "Voice call unavailable",
            LexKeys.CHAT_VIDEO_DISABLED to "Video call unavailable",
            LexKeys.CHAT_BACK to "Back",
            LexKeys.CHAT_DESCRIPTION to "{title}, {preview}, {count} unread",
            LexKeys.CHAT_DESCRIPTION_READ to "{title}, {preview}",
            LexKeys.CHAT_HEADING to "{title}, {subtitle}",
            LexKeys.CHAT_JOIN to "{left}, {right}",
            LexKeys.CHAT_TITLE to "Chats",
            LexKeys.CHAT_EARLIER to "{count} earlier messages",
            LexKeys.CHAT_MESSAGES to "Messages",
        )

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

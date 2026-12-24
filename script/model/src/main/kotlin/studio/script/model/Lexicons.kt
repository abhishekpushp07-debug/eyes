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
    public const val LIVE_PLACEHOLDER: String = "chat.composer.placeholder"
    public const val LIVE_SEND: String = "chat.composer.send"
    public const val LIVE_FINISH: String = "chat.composer.finish"
    public const val LIVE_MESSAGE: String = "chat.composer.message"
    public const val LIVE_REPLY_ACTION: String = "chat.a11y.reply"
    public const val LIVE_TRAY_ONE: String = "chat.tray.one"
    public const val LIVE_TRAY_COUNT: String = "chat.tray.count"
    public const val LIVE_DISABLED: String = "chat.tray.disabled"
    public const val LIVE_TYPING_ONE: String = "chat.typing.one"
    public const val LIVE_TYPING_PAIR: String = "chat.typing.pair"
    public const val LIVE_MENU_SAVE: String = "chat.menu.save"
    public const val LIVE_MENU_USE: String = "chat.menu.use"
    public const val LIVE_MENU_INFO: String = "chat.menu.info"
    public const val LIVE_DRAFT_DELETED: String = "chat.draft.deleted"
    public const val LIVE_INFO_TYPED: String = "chat.info.typed"
    public const val LIVE_INFO_SENT: String = "chat.info.sent"
    public const val LIVE_INFO_DELIVERED: String = "chat.info.delivered"
    public const val LIVE_INFO_READ: String = "chat.info.read"
    public const val LIVE_INFO_TAKEN: String = "chat.info.taken"
    public const val LIVE_INFO_FILE_SENT: String = "chat.info.fileSent"
    public const val LIVE_INFO_DEVICE: String = "chat.info.device"
    public const val LIVE_DELAYED: String = "msg.delayed"
    public const val LIVE_FORWARDED: String = "chat.action.forwarded"
    public const val LIVE_ANNOUNCE: String = "chat.a11y.incoming"
    public const val MEDIA_BY_TIME: String = "chat.media.byTime"
    public const val MEDIA_SAVE: String = "chat.media.save"
    public const val MEDIA_SPOKEN: String = "chat.media.spoken"
    public const val MEDIA_NO_TRANSCRIPT: String = "chat.media.noTranscript"
    public const val MEDIA_FORWARD_LABEL: String = "chat.media.forwardLabel"
    public const val MEDIA_ONE_MESSAGE: String = "chat.media.oneMessage"
    public const val MEDIA_MESSAGES: String = "chat.media.messages"
    public const val MEDIA_ONE_PAGE: String = "chat.media.onePage"
    public const val MEDIA_PAGES: String = "chat.media.pages"
    public const val MEDIA_FILE_DETAIL: String = "chat.media.fileDetail"
    public const val MEDIA_RIDE_SHARED: String = "chat.media.rideShared"
    public const val MEDIA_RIDE_UPDATE: String = "chat.media.rideUpdate"
    public const val MEDIA_LOOP_BADGE: String = "chat.media.loopBadge"
    public const val MEDIA_EMPTY: String = "chat.media.empty"
    public const val MEDIA_VOICE_NOTES: String = "chat.media.voiceNotes"
    public const val MEDIA_DIFFERENCES: String = "chat.media.differences"
    public const val MEDIA_PHOTO_ALT: String = "chat.media.photoAlt"
    public const val MEDIA_PHOTOS: String = "chat.media.photos"
    public const val MEDIA_SCREENSHOT: String = "chat.media.screenshot"
    public const val MEDIA_SCAN: String = "chat.media.scan"
    public const val MEDIA_VOICE_DURATION: String = "chat.media.voiceDuration"
    public const val MEDIA_DETAIL: String = "chat.media.detail"
    public const val MEDIA_FORWARD_COUNT: String = "chat.media.forwardCount"
    public const val MEDIA_FORWARD_SINGLE: String = "chat.media.forwardSingle"
    public const val MEDIA_SEPARATOR: String = "chat.media.separator"
    public const val MEDIA_RIDE_STATUS: String = "chat.media.rideStatus"
    public const val MEDIA_VIDEO_LOOP: String = "chat.media.videoLoop"
    public const val MEDIA_CAPTION: String = "chat.media.caption"
    public const val MEDIA_ATTACHMENT: String = "chat.media.attachment"
    public const val CHAT_TYPING: String = "chat.typing"
    public const val CHAT_LINK_DISABLED: String = "chat.a11y.link"
    public const val CHAT_TODAY: String = "chat.today"
    public const val CHAT_YESTERDAY: String = "chat.yesterday"
    public const val CHAT_LAST_SEEN: String = "chat.lastSeen"
    public const val CHAT_ONLINE: String = "chat.online"
    public const val CHAT_DELETED: String = "chat.deleted"
    public const val CHAT_MEMBER_CREATED: String = "chat.member.created"
    public const val CHAT_MEMBER_ADDED: String = "chat.member.added"
    public const val CHAT_MEMBER_ADDED_YOU: String = "chat.member.addedYou"
    public const val CHAT_MEMBER_REMOVED: String = "chat.member.removed"
    public const val CHAT_MEMBER_LEFT: String = "chat.member.left"
    public const val CHAT_MEMBER_JOINED: String = "chat.member.joined"
    public const val CHAT_FORWARDED: String = "chat.forwarded"
    public const val CHAT_PHOTO: String = "chat.media.photo"
    public const val CHAT_VIDEO: String = "chat.media.video"
    public const val CHAT_VOICE: String = "chat.media.voice"
    public const val CHAT_AUDIO: String = "chat.media.audio"
    public const val CHAT_DOCUMENT: String = "chat.media.document"
    public const val CHAT_STICKER: String = "chat.media.sticker"
    public const val CHAT_LOCATION: String = "chat.media.location"
    public const val CHAT_CONTACT: String = "chat.media.contact"
    public const val CHAT_NEW_MESSAGES: String = "chat.newMessages"
    public const val CHAT_NEW_MESSAGE: String = "chat.newMessage"
    public const val CHAT_OLD: String = "chat.old"
    public const val CHAT_GROUP_PREVIEW: String = "chat.groupPreview"
    public const val CHAT_GROUP_CREATED: String = "chat.info.created"
    public const val CHAT_INFO: String = "chat.info.title"
    public const val CHAT_PINNED: String = "chat.info.pinned"
    public const val CHAT_PIN_ENTRY: String = "chat.info.entry"
    public const val CHAT_MEMBERS: String = "chat.info.members"
    public const val CHAT_ADMIN: String = "chat.info.admin"
    public const val CHAT_YOU: String = "chat.info.you"
    public const val CHAT_PAST: String = "chat.info.past"
    public const val CHAT_ADDED_AT: String = "chat.info.addedAt"
    public const val CHAT_REMOVED_AT: String = "chat.info.removedAt"
    public const val CHAT_COMMON: String = "chat.info.common"
    public const val CHAT_UNKNOWN: String = "chat.info.unknown"
    public const val CHAT_SHARED: String = "chat.info.media"
    public const val CHAT_ABOUT: String = "chat.info.about"
    public const val CHAT_SEARCH: String = "chat.search.all"
    public const val CHAT_SEARCH_THREAD: String = "chat.search.thread"
    public const val CHAT_SEARCH_LATER: String = "chat.search.later"
    public const val CHAT_CALL_DISABLED: String = "chat.a11y.call"
    public const val CHAT_VIDEO_DISABLED: String = "chat.a11y.video"
    public const val CHAT_BACK: String = "chat.a11y.back"
    public const val CHAT_DESCRIPTION: String = "chat.a11y.description"
    public const val CHAT_DESCRIPTION_READ: String = "chat.a11y.read"
    public const val CHAT_HEADING: String = "chat.a11y.heading"
    public const val CHAT_JOIN: String = "chat.names.join"
    public const val CHAT_TITLE: String = "chat.title"
    public const val CHAT_EARLIER: String = "chat.earlier"
    public const val CHAT_MESSAGES: String = "chat.messages"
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
    public const val COMPARE_CONFIRM: String = "compare.confirm"
    public const val COMPARE_CHOOSE: String = "compare.choose"
    public const val COMPARE_DETAILS: String = "compare.details"
    public const val COMPARE_SWAP: String = "compare.swap"
    public const val COMPARE_TEMPLATE: String = "compare.template"
    public const val GUIDE_DIVIDER: String = "guide.divider"
    public const val GUIDE_CHIP: String = "guide.chip"
    public const val GUIDE_RING: String = "guide.ring"
    public const val GUIDE_SEARCH: String = "guide.search"
    public const val COMPARE_HOLD: String = "compare.hold"
    public const val COMPARE_DIVIDER: String = "compare.divider"
    public const val COMPARE_EARLIER: String = "compare.earlier"
    public const val COMPARE_LATER: String = "compare.later"
    public const val COMPARE_DESCRIBE_EARLIER: String = "compare.describeEarlier"
    public const val COMPARE_DESCRIBE_LATER: String = "compare.describeLater"
    public const val COMPARE_ELSEWHERE: String = "compare.elsewhere"
    public const val COMPARE_PLACES: String = "compare.places"
    public const val ORDER_EARLIER: String = "order.earlier"
    public const val ORDER_LATER: String = "order.later"
    public const val NOTEBOOK_PAGES: String = "notebook.pages"
    public const val NOTEBOOK_CARDS: String = "notebook.cards"
    public const val NOTEBOOK_EMPTY: String = "notebook.empty"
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
            LexKeys.LIVE_PLACEHOLDER to "Message",
            LexKeys.LIVE_SEND to "Send",
            LexKeys.LIVE_FINISH to "Complete",
            LexKeys.LIVE_MESSAGE to "Your message, {body}",
            LexKeys.LIVE_REPLY_ACTION to "Reply to this message",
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
            LexKeys.CHAT_TYPING to "typing…",
            LexKeys.CHAT_LINK_DISABLED to "Link, not available",
            LexKeys.CHAT_TODAY to "Today",
            LexKeys.CHAT_YESTERDAY to "Yesterday",
            LexKeys.CHAT_LAST_SEEN to "last seen {when}",
            LexKeys.CHAT_ONLINE to "online",
            LexKeys.CHAT_DELETED to "This message was deleted",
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
            LexKeys.COMPARE_CONFIRM to "Answer with this spot?",
            LexKeys.COMPARE_CHOOSE to "Choose an item",
            LexKeys.COMPARE_DETAILS to "Details",
            LexKeys.COMPARE_SWAP to "Swap",
            LexKeys.COMPARE_TEMPLATE to "Template",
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

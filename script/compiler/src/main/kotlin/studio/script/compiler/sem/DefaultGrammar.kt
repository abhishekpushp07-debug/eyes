package studio.script.compiler.sem

import studio.script.model.TitleManifest

public object EventKinds {
    public const val NARRATION: String = "narration"
    public const val CARD: String = "card"
    public const val TYPING_START: String = "typing.start"
    public const val TYPING_STOP: String = "typing.stop"
    public const val PRESENCE_SEEN: String = "presence.seen"
    public const val PRESENCE_ONLINE: String = "presence.online"
    public const val GROUP_CREATED: String = "group.created"
    public const val GROUP_JOINED: String = "group.joined"
    public const val GROUP_ADDED: String = "group.added"
    public const val GROUP_REMOVED: String = "group.removed"
    public const val GROUP_LEFT: String = "group.left"
    public const val MSG_DELETED: String = "msg.deleted"
    public const val MSG_PRIVATE: String = "msg.private"
    public const val MSG_MEDIA: String = "msg.media"
    public const val MSG_DELAYED: String = "msg.delayed"
    public const val CALL_MISSED: String = "call.missed"
    public const val CALL_INCOMING: String = "call.incoming"
    public const val CALL_DIALING: String = "call.dialing"
    public const val CALL_ENDED: String = "call.ended"
    public const val REMINDER: String = "reminder"
    public const val DRAFT_DELETED: String = "draft.deleted"
    public const val RIDE_SHARED: String = "ride.shared"
    public const val RIDE_UPDATE: String = "ride.update"
    public const val LEDGER_OPEN: String = "ledger.open"
    public const val LEDGER_SYNCED: String = "ledger.synced"
    public const val PERM_REQUEST: String = "perm.request"
    public const val RECORDER_ON: String = "recorder.on"
    public const val RECORDER_OFF: String = "recorder.off"
    public const val APP_NOTICE: String = "app.notice"
    public const val BANNERS: String = "banners"
    public const val EMAIL: String = "email"
    public const val LOCATION: String = "location"
}

internal fun defaultRules(title: TitleManifest): List<EventRule> =
    conversationRules + messageRules + reminderRules + appRules(title) + otherRules

private val conversationRules =
    listOf(
        EventRule(
            EventKinds.TYPING_START,
            "^(?<who>.+) is typing…$|^(?<me>You) are typing…$",
        ),
        EventRule(
            EventKinds.TYPING_STOP,
            "^typing stopped$",
        ),
        EventRule(
            EventKinds.PRESENCE_SEEN,
            "^(?<who>.+) · last seen (?<when>.+)$",
        ),
        EventRule(
            EventKinds.PRESENCE_ONLINE,
            "^(?<who>.+) · online$",
        ),
        EventRule(
            EventKinds.GROUP_CREATED,
            "^(?<who>.+) created this group · (?<members>.+)$",
        ),
        EventRule(
            EventKinds.GROUP_JOINED,
            "^(?<who>.+) joined using this group's invite link$",
        ),
        EventRule(
            EventKinds.GROUP_ADDED,
            "^(?<actor>[^·.,!?:\"]+?) added (?<target>[^·.,!?:\"]+)$",
        ),
        EventRule(
            EventKinds.GROUP_REMOVED,
            "^(?<actor>[^·.,!?:\"]+?) removed (?<target>[^·.,!?:\"]+)$",
        ),
        EventRule(
            EventKinds.GROUP_LEFT,
            "^(?<who>[^·]+) left$",
        ),
    )

internal val missedCallRule =
    EventRule(
        EventKinds.CALL_MISSED,
        "^Missed voice call · (?<who>.+) · (?<at>[\\d.:]+)$|^(?<n>\\d+) missed voice calls · (?<who2>.+)$",
    )

private val messageRules =
    listOf(
        EventRule(
            EventKinds.MSG_DELETED,
            "^This message was deleted$",
        ),
        EventRule(
            EventKinds.MSG_PRIVATE,
            "^(?<who>.+) sent you a private message$",
        ),
        EventRule(
            EventKinds.MSG_MEDIA,
            "^(?:(?<thread>[^·]+) · )?(?<who>[^·]+) sent a (?<kind>photo|document)(?: · (?<desc>.+))?$",
        ),
        EventRule(
            EventKinds.MSG_DELAYED,
            "^(?<n>\\d+) message · typed (?<typed>[\\d.]+) · sent now, (?<why>.+)$",
        ),
        missedCallRule,
        EventRule(
            EventKinds.CALL_INCOMING,
            "^Incoming (?<kind>voice|video) call · (?<who>.+)$",
        ),
        EventRule(
            EventKinds.CALL_DIALING,
            "^Calling · (?<who>.+) · ringing$",
        ),
        EventRule(
            EventKinds.CALL_ENDED,
            "^(?<label>[\\w ]*call) ended · (?<who>[^·]+) · (?<dur>\\d+ min \\d+ sec)(?: · (?<note>.+))?$",
        ),
    )

private val reminderRules =
    listOf(
        EventRule(
            EventKinds.REMINDER,
            "^Reminder · \"(?<label>.+)\"$",
        ),
        EventRule(
            EventKinds.DRAFT_DELETED,
            "^Draft, deleted at (?<at>[\\d.]+) · \"(?<text>.+)\"$",
        ),
        EventRule(
            EventKinds.RIDE_SHARED,
            "^(?<who>[^·.,!?:\"]+) shared a ride with you: \"(?<status>.+)\"\\.?$",
        ),
        EventRule(
            EventKinds.RIDE_UPDATE,
            "^Ride shared by (?<who>.+) · \"(?<status>.+)\"$",
        ),
    )

private fun appRules(title: TitleManifest): List<EventRule> {
    fun labels(kind: String): String {
        val names = title.apps.filter { it.kind == kind }.map { Regex.escape(it.label) }
        return if (names.isEmpty()) "(?!)" else names.joinToString("|", "(?:", ")")
    }
    return listOf(
        EventRule(
            EventKinds.LEDGER_OPEN,
            "^${labels("ledger")} · your day page$",
        ),
        EventRule(
            EventKinds.LEDGER_SYNCED,
            "^${labels("ledger")} synced · (?<acct>.+)$",
        ),
        EventRule(
            EventKinds.PERM_REQUEST,
            "^(?<app>.+) wants permission · (?<perms>.+)$",
        ),
        EventRule(
            EventKinds.RECORDER_ON,
            "^${labels("recorder")} · on(?: · (?<note>.+))?$",
        ),
        EventRule(
            EventKinds.RECORDER_OFF,
            "^${labels("recorder")} · stopped · (?<dur>.+)$",
        ),
        EventRule(
            EventKinds.APP_NOTICE,
            "^(?<app>${labels("external")}) · (?<text>.+)$",
        ),
    )
}

private val otherRules =
    listOf(
        EventRule(
            EventKinds.BANNERS,
            "^Banners over whatever you have open: (?<list>.+)$",
        ),
        EventRule(
            EventKinds.EMAIL,
            "^From (?<from>\\S+@\\S+), (?<date>[^·]+) · \"(?<body>.+)\"$",
        ),
        EventRule(
            EventKinds.LOCATION,
            "^You are at (?<place>[^·]+)(?: · (?<rest>.+))?$",
        ),
    )

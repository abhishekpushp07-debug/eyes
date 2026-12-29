package studio.script.model.story

import studio.script.model.ir.SysEvent

/** Story facts that travel as system events. The compiler writes them, the engine reads them, nobody ever sees one. */
public object StoryEvents {
    /** The phone changes hands. It is as silent as the others, but the story stops until the player takes the new one up. */
    public const val HANDOVER: String = "phone.handover"

    /** Somebody begins to read a conversation on another screen, or stops. */
    public const val WATCH_OPENED: String = "watch.opened"
    public const val WATCH_CLOSED: String = "watch.closed"

    /** Somebody comes to know something. */
    public const val FACT_LEARNED: String = "fact.learned"

    /** An object is in somebody's hands from here on. */
    public const val THING_HELD: String = "thing.held"

    /** An answer is taken without a word on whether it was right, and later spoken about. */
    public const val SEAL_CLOSED: String = "seal.closed"
    public const val SEAL_OPENED: String = "seal.opened"

    /** They wait for nobody, notify nobody, make no sound and are never drawn. A new fact adds its name here. */
    public val silent: Set<String> =
        setOf(
            HANDOVER,
            WATCH_OPENED,
            WATCH_CLOSED,
            FACT_LEARNED,
            THING_HELD,
            SEAL_CLOSED,
            SEAL_OPENED,
        )

    /** Kinds the phone shows or rings for in its own way. A new visible kind adds its name here, or nobody meets it. */
    private val known =
        setOf(
            "app.notice",
            "banners",
            "call.dialing",
            "call.ended",
            "call.incoming",
            "call.missed",
            "card",
            "contact.gone",
            "draft.deleted",
            "email",
            "group.added",
            "group.created",
            "group.joined",
            "group.left",
            "group.removed",
            "ledger.open",
            "ledger.synced",
            "msg.delayed",
            "msg.deleted",
            "msg.media",
            "msg.private",
            "perm.request",
            "presence.gone",
            "presence.online",
            "presence.seen",
            "recorder.off",
            "recorder.on",
            "reminder",
            "ride.shared",
            "ride.update",
            "typing.start",
            "typing.stop",
            "watch.seen",
        )

    /** The fields that hold a text for the player whatever the kind. */
    private val words = listOf("label", "text", "body", "desc")

    /** A fact, or an unknown kind that brings no words of its own. A name of a kind is never a text for the player. */
    public fun isSilent(event: SysEvent): Boolean =
        event.kind in silent || (event.kind !in known && words.all { event.fields[it].isNullOrBlank() })
}

package studio.ui.kit.tokens

import java.util.Collections

/** Only stable cue IDs cross this boundary. The title sound set owns asset lookup. */
public object Sounds {
    public val send: String = "ui.send"
    public val receive: String = "ui.receive"
    public val receiveOther: String = "ui.receive.other"
    public val notify: String = "ui.notify"
    public val pin: String = "ui.pin"
    public val right: String = "ui.right"
    public val wrong: String = "ui.wrong"
    public val lock: String = "ui.lock"
    public val unlock: String = "ui.unlock"
    public val card: String = "ui.card"

    /** A sheet of paper lands on wood. */
    public val paper: String = "ui.paper"
    public val removed: String = "ui.removed"
    public val reminder: String = "ui.reminder"
    public val call: String = "ui.call"

    /** Played by the page of a call, twice in three seconds, for as long as it rings. */
    public val ring: String = "ui.ring"
    public val ringback: String = "ui.ringback"

    public val all: List<String> =
        Collections.unmodifiableList(
            listOf(
                send,
                receive,
                receiveOther,
                notify,
                pin,
                right,
                wrong,
                lock,
                unlock,
                card,
                removed,
                reminder,
                call,
            ) +
                listOf(ring, ringback, paper),
        )

    public fun forCue(id: String): String? =
        when (id) {
            "pin.saved" -> pin
            "proof.confirm" -> right
            "proof.reject" -> wrong
            "card.earned" -> card
            "member.removed" -> removed
            "reminder" -> reminder
            "call" -> call
            "episode.end" -> lock
            else -> messageOrToken(id)
        }

    private fun messageOrToken(id: String): String? =
        when (id) {
            "message.sent" -> send
            "message.incoming" -> receive
            "message.elsewhere" -> receiveOther
            else -> id.takeIf { it in all }
        }
}

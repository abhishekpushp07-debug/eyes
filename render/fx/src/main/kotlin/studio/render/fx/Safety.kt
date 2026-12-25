@file:Suppress("ktlint:standard:filename")

package studio.render.fx

import studio.ui.kit.tokens.Sounds

/** The visual event is authoritative. Audio and touch are optional reinforcements of that event. */
public enum class VisibleCue { BUBBLE, BANNER, REMOVAL_ROW, PIN_CARD, REMINDER_ROW, CALL_ROW }

public fun visualForCue(id: String): VisibleCue? =
    when (Sounds.forCue(id)) {
        Sounds.receive, Sounds.send -> VisibleCue.BUBBLE
        Sounds.receiveOther, Sounds.notify -> VisibleCue.BANNER
        Sounds.removed -> VisibleCue.REMOVAL_ROW
        Sounds.pin -> VisibleCue.PIN_CARD
        Sounds.reminder -> VisibleCue.REMINDER_ROW
        Sounds.call -> VisibleCue.CALL_ROW
        else -> if (id == Effects.SHAKE) VisibleCue.REMOVAL_ROW else null
    }

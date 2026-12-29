package studio.engine.phone

import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Target

/**
 * One first look at a thing on somebody else's phone, and what that phone's clock said when it was opened.
 * A wrong try at a lock is a look too: its [target] is the text that was typed. No page may print that text.
 */
public data class LookEntry(
    val phone: PhoneId,
    val target: Target,
    val at: StoryInstant,
)

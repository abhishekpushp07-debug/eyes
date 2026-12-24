package studio.apps.chat.timeline

import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.LexKeys

private const val PREVIOUS_DAY = -1440L
private const val FIRST = 1

/** Only a revealed delayed-message notice supplies the typing clock for the message immediately after it. */
internal fun Item?.typedAt(): StoryInstant? {
    if (this !is Item.Pill || event.kind != LexKeys.LIVE_DELAYED) return null
    val sent = at ?: return null
    val clock = StoryClock.parse(event.fields["typed"] ?: return null).getOrNull() ?: return null
    val typed = StoryInstant(sent.date, clock)
    return if (typed > sent) typed + PREVIOUS_DAY else typed
}

internal fun Item.Pill.delayLabel(words: Lexicon): String? {
    val typed = typedAt() ?: return null
    val sent = at ?: return null
    val count = event.fields["n"]?.toIntOrNull()?.takeIf { it >= FIRST } ?: FIRST
    return words.text(
        LexKeys.LIVE_DELAYED,
        "count" to count.toString(),
        "typed" to typed.clock.format(),
        "sent" to sent.clock.format(),
    )
}

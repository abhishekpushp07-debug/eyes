package studio.apps.chat.live

import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.PillEvent
import studio.apps.chat.timeline.PillRegistry
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.LexKeys

private const val KIND = LexKeys.LIVE_DELAYED
private const val CLOCK = "clock"

/** Delivery determines position. Only the displayed timestamp switches to the earlier typing time. */
internal data class DelayedMessage(
    val item: BubbleInput,
    val typed: StoryInstant,
    val sent: StoryInstant,
    val count: Int,
) {
    fun bubble(): BubbleInput = item.copy(meta = typed.clock.format())

    fun info(
        sender: String,
        outgoing: Boolean,
    ): MessageInfo = MessageInfo(sender, ReceiptTimes(sent), outgoing, typed)

    fun event(raw: String): PillEvent =
        PillEvent(
            KIND,
            raw,
            mapOf("count" to count.toString(), "typed" to typed.clock.format(), "sent" to sent.clock.format()),
        )

    companion object {
        fun install(
            registry: PillRegistry,
            words: Lexicon,
        ): PillRegistry =
            registry.register(KIND) { event ->
                PillContent(words.text(KIND, *event.fields.toList().toTypedArray()), CLOCK)
            }
    }
}

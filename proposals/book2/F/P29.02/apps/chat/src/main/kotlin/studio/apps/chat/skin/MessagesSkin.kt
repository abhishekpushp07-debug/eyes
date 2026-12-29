package studio.apps.chat.skin

import studio.apps.chat.HeaderStyle
import studio.apps.chat.Skin
import studio.apps.chat.composer.ComposerWords
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.subtitle
import studio.apps.chat.timeline.BubbleCorners
import studio.apps.chat.timeline.BubbleSpec
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.script.model.NumberId
import studio.script.model.ThreadKind
import kotlin.math.roundToInt

internal data class SkinWords(val composer: ComposerWords, val delivered: String?)
internal data class Delivery(val index: Int, val label: String)

/** Resolve once per lexicon and host. Preserve the shared send, finish and spoken-message templates. */
internal fun Skin.words(base: ComposerWords, lexicon: Lexicon): SkinWords {
    if (header == HeaderStyle.CHAT) return SkinWords(base, null)
    val entries = lexicon.snapshot()
    val hint = entries["$prefix.composer.placeholder"] ?: "Text message"
    return SkinWords(base.copy(placeholder = hint), entries["$prefix.receipt.delivered"] ?: "Delivered")
}

internal fun Skin.initial(label: ThreadLabel): String? =
    if (header == HeaderStyle.MESSAGES) Graphemes.take(label.title.trimStart(), 1) else null

/** The caller supplies only the revealed direct peer's display mask. */
internal fun Skin.subtitle(
    state: HeaderState,
    words: HeaderWords,
    typingLabel: String,
    number: NumberId?,
): String {
    if (header == HeaderStyle.CHAT) return state.subtitle(this, words, typingLabel)
    return when (state.label.kind) {
        ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER ->
            number?.masked?.takeUnless { it.isBlank() || it == state.label.title }.orEmpty()
        ThreadKind.GROUP, ThreadKind.ARCHIVE, ThreadKind.APP -> ""
    }
}

/** Keep the shared tail on the sender's side and the original run spacing. */
internal fun Skin.corners(outgoing: Boolean, last: Boolean, density: Float): BubbleCorners {
    val base = BubbleSpec.corners(outgoing, last, density)
    val radius = (radiusDp * density).roundToInt().coerceAtLeast(0)
    return base.copy(
        standard = radius,
        bottomLeft = if (last && !outgoing) base.bottomLeft else radius,
        bottomRight = if (last && outgoing) base.bottomRight else radius,
    )
}

/** Once per revealed prefix in chronological order. Never fall back to a previous acknowledged send. */
internal inline fun SkinWords.delivery(
    size: Int,
    outgoing: (Int) -> Boolean,
    receipt: (Int) -> Receipt?,
): Delivery? {
    val text = delivered ?: return null
    for (index in size - 1 downTo 0) {
        if (!outgoing(index)) continue
        return when (receipt(index)) {
            Receipt.DELIVERED, Receipt.READ -> Delivery(index, text)
            Receipt.SENT, null -> null
        }
    }
    return null
}

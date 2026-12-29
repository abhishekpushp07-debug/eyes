package studio.script.compiler.resolve

import studio.kernel.Fold
import studio.script.compiler.ast.Item

private val label = Regex("""\[forwarded]\s*""")
private val bundle = Regex("""\[forwarded: ([^\[\]]+)].*""")

/** `[forwarded]` is a mark over a message. The phone does not count it among the words, so nobody can quote it. */
internal fun Item.Message.shownText(): String =
    text.replace(label, "").let { bundle.matchEntire(it.trim())?.groupValues?.last() ?: it }

/** Whether the phone shows the same words in both bubbles. */
internal fun Item.Message.saysTheSame(other: Item.Message): Boolean =
    Fold.normalize(shownText()) == Fold.normalize(other.shownText())

/** Whether somebody only hands on what is said here. */
internal fun Item.Message.isPassedOn(): Boolean =
    MediaTags
        .extract(this)
        .value.media
        .any { it == Media.ForwardedLabel || it is Media.ForwardBundle }

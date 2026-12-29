package studio.ui.phone.plugin

import studio.kernel.ContactId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

private const val MAX_VISIBLE = 4
private const val MASK = "••••"
private const val MARKS = "•*"
private const val SEPARATORS = " +-().\u00A0\u202F"

/** Unknown contacts may show an already masked label. Never derive digits from an unmasked number. */
public fun maskedNumber(label: String): String {
    val safe =
        label.any { it in MARKS } &&
            label.count(Char::isDigit) <= MAX_VISIBLE &&
            label.all { it.isDigit() || it in MARKS || it in SEPARATORS }
    return if (safe) label else MASK
}

/** An anonymous participant can also appear in a regular direct contact thread. */
public fun ThreadDef.isAnonymousNumber(anonymousContacts: Set<ContactId>): Boolean =
    when (kind) {
        ThreadKind.UNKNOWN_NUMBER -> true
        ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.ARCHIVE, ThreadKind.CALL -> members.any { it in anonymousContacts }
        ThreadKind.APP, ThreadKind.GROUP -> false
    }

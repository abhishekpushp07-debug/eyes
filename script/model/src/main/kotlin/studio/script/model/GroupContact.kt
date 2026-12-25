package studio.script.model

import studio.kernel.Lexicon
import studio.script.model.ir.SysEvent

private const val MARKS = "•*"
private const val SEPARATORS = " +-().\u00A0\u202F"
private const val MAX_VISIBLE = 4
private const val MASK = "••••"

private fun Char.phonePart(): Boolean = isDigit() || this in MARKS || this in SEPARATORS

/** Only a masked number followed by a name is decoration. A number alone can itself be a contact. */
private fun String.withoutNumber(): String {
    val start = indexOfFirst { !it.phonePart() }
    val masked = start > indices.first && this[start.dec()].isWhitespace() && take(start).any { it in MARKS }
    return if (masked) substring(start) else this
}

/** Group events accept informal names. Keep the speaker rules for authored dialogue strict. */
public fun Cast.groupContact(label: String): Contact? {
    val name = label.trim().withoutNumber()
    if (name.equals("you", ignoreCase = true)) return contacts.singleOrNull { it.kind == ContactKind.ME }
    return resolve(name) ?: contacts.find { it.id.value == name }
        ?: contacts.singleOrNull { it.name.substringBefore(' ') == name }
}

private fun Contact?.displayName(): String =
    when {
        this == null -> MASK
        kind != ContactKind.UNKNOWN_NUMBER -> name
        name.any { it in MARKS } && name.count(Char::isDigit) <= MAX_VISIBLE && name.all(Char::phonePart) -> name
        else -> MASK
    }

private fun SysEvent.membershipKey(player: Boolean): String? =
    when (kind) {
        "group.created" -> LexKeys.CHAT_MEMBER_CREATED
        "group.added" -> if (player) LexKeys.CHAT_MEMBER_ADDED_YOU else LexKeys.CHAT_MEMBER_ADDED
        "group.removed" -> LexKeys.CHAT_MEMBER_REMOVED
        "group.left" -> LexKeys.CHAT_MEMBER_LEFT
        "group.joined" -> LexKeys.CHAT_MEMBER_JOINED
        else -> null
    }

/** Render only structured contacts, never the raw event or an unrecognised label. */
public fun Cast.membershipText(
    event: SysEvent,
    lexicon: Lexicon,
): String? {
    val fields = event.fields
    val target = (fields["target"] ?: fields["member"] ?: fields["contact"])?.let(::groupContact)
    val key = event.membershipKey(target?.kind == ContactKind.ME) ?: return null
    val actor = (fields["actor"] ?: fields["who"])?.let(::groupContact)
    return lexicon.text(key, "actor" to actor.displayName(), "target" to target.displayName())
}

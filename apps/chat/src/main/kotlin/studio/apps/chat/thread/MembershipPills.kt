package studio.apps.chat.thread

import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.SysEvent
import studio.ui.phone.plugin.maskedNumber

internal enum class MembershipKind { CREATED, ADDED, ADDED_YOU, REMOVED, LEFT, JOINED }

internal data class MembershipLine(
    val kind: MembershipKind,
    val actor: String,
    val target: String = "",
)

internal class MembershipWords(
    private val lexicon: Lexicon,
    private val key: (MembershipKind) -> String,
) {
    fun text(event: MembershipLine): String =
        lexicon.text(key(event.kind), "actor" to event.actor, "target" to event.target)
}

private fun Cast.contact(label: String): Contact? = resolve(label) ?: contacts.find { it.id.value == label }

private fun Contact?.displayName(): String =
    if (this == null || kind == ContactKind.UNKNOWN_NUMBER) maskedNumber(this?.name.orEmpty()) else name

private fun membershipKind(wire: String): MembershipKind? =
    when (wire) {
        "group.created" -> MembershipKind.CREATED
        "group.added" -> MembershipKind.ADDED
        "group.removed" -> MembershipKind.REMOVED
        "group.left" -> MembershipKind.LEFT
        "group.joined" -> MembershipKind.JOINED
        else -> null
    }

/** Resolve the same structured names, aliases and contact ids as the roster. Never use the raw line. */
internal fun Cast.membership(event: SysEvent): MembershipLine? {
    val kind = membershipKind(event.kind) ?: return null
    val fields = event.fields
    val actor = contact((fields["actor"] ?: fields["who"]).orEmpty().trim()).displayName()
    if (kind != MembershipKind.ADDED && kind != MembershipKind.REMOVED) return MembershipLine(kind, actor)
    val target = contact((fields["target"] ?: fields["member"]).orEmpty().trim())
    val addedYou = kind == MembershipKind.ADDED && target?.kind == ContactKind.ME
    return MembershipLine(if (addedYou) MembershipKind.ADDED_YOU else kind, actor, target.displayName())
}

@file:UseSerializers(ContactIdSerializer::class, AssetIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ValidationScope
import studio.kernel.validate

@Serializable
@ConsistentCopyVisibility
public data class Cast private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val contacts: List<Contact>,
    @Serializable(with = FrozenListSerializer::class)
    val threads: List<ThreadDef> = emptyList(),
) {
    public constructor(
        contacts: Collection<Contact>,
        threads: Collection<ThreadDef> = emptyList(),
    ) : this(
        contacts.frozenList(),
        threads.frozenList(),
    )

    public fun resolve(speaker: String): Contact? = contacts.find { it.name == speaker || speaker in it.aliases }

    public fun thread(written: String): ThreadDef? = threads.find { it.written == written.removePrefix("@ ").trim() }

    public fun validate(): Outcome<Cast> =
        validate {
            uniqueIds("contacts", contacts.map { it.id })
            uniqueIds("threads", threads.map { it.id })

            val players = contacts.indices.filter { contacts[it].kind == ContactKind.ME }
            val path = players.lastOrNull()?.let { "contacts[$it].kind" } ?: "contacts"
            check(players.size == PLAYER_COUNT, ProblemCode.SEMANTIC_CAST_ME, fieldRef(path)) {
                "Expected exactly one player contact, found ${players.size}"
            }
            checkSpeakers(contacts)
            this@Cast
        }
}

@Serializable
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class Contact private constructor(
    val id: ContactId,
    val name: String,
    @Serializable(with = FrozenListSerializer::class)
    val aliases: List<String> = emptyList(),
    val kind: ContactKind = ContactKind.PERSON,
    val typing: TypingProfile = TypingProfile(),
    @Serializable(with = FrozenListSerializer::class)
    val brushOffs: List<String> = emptyList(),
    val exhausted: String? = null,
    val avatar: AssetId? = null,
    val colourSeed: Int = DEFAULT_COLOUR_SEED,
) {
    public constructor(
        id: ContactId,
        name: String,
        aliases: Collection<String> = emptyList(),
        kind: ContactKind = ContactKind.PERSON,
        typing: TypingProfile = TypingProfile(),
        brushOffs: Collection<String> = emptyList(),
        exhausted: String? = null,
        avatar: AssetId? = null,
        colourSeed: Int = DEFAULT_COLOUR_SEED,
    ) : this(
        id,
        name,
        aliases.frozenList(),
        kind,
        typing,
        brushOffs.frozenList(),
        exhausted,
        avatar,
        colourSeed,
    )
}

@Serializable
public data class TypingProfile(
    val cps: Double = DEFAULT_CPS,
    val hesitationChance: Double = DEFAULT_HESITATION,
    val burstGapMs: Long = DEFAULT_BURST_MS,
    val indicator: Boolean = true,
) {
    internal fun valid(): Boolean =
        cps.isFinite() && cps > ZERO &&
            hesitationChance in ZERO..CERTAIN && burstGapMs >= NO_GAP
}

@Serializable
public enum class ContactKind {
    ME,
    PERSON,
    SYSTEM,
    UNKNOWN_NUMBER,
}

private fun ValidationScope.checkSpeakers(contacts: List<Contact>) {
    val speakers = mutableSetOf<String>()
    contacts.forEachIndexed { index, contact ->
        val path = "contacts[$index]"
        check(contact.name.isNotBlank(), ProblemCode.SEMANTIC_CONTACT_NAME, fieldRef("$path.name")) {
            "Contact ${contact.id} needs a display name"
        }
        check(speakers.add(contact.name), ProblemCode.SEMANTIC_DUPLICATE_ALIAS, fieldRef("$path.name")) {
            "Duplicate speaker name ${contact.name}"
        }
        check(contact.typing.valid(), ProblemCode.SEMANTIC_TYPING_RANGE, fieldRef("$path.typing")) {
            "Typing needs a positive speed, a probability from 0 to 1 and a nonnegative burst gap"
        }
        val aliases = mutableSetOf<String>()
        contact.aliases.forEachIndexed { aliasIndex, alias ->
            val unique = aliases.add(alias) && (alias == contact.name || speakers.add(alias))
            check(
                alias.isNotBlank() && unique,
                ProblemCode.SEMANTIC_DUPLICATE_ALIAS,
                fieldRef("$path.aliases[$aliasIndex]"),
            ) {
                "Empty or duplicate speaker alias '$alias'"
            }
        }
    }
}

private const val PLAYER_COUNT = 1
private const val DEFAULT_COLOUR_SEED = 0
private const val DEFAULT_CPS = 18.0
private const val DEFAULT_HESITATION = 0.1
private const val DEFAULT_BURST_MS = 350L
private const val ZERO = 0.0
private const val CERTAIN = 1.0
private const val NO_GAP = 0L

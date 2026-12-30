@file:UseSerializers(ContactIdSerializer::class, PhoneIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.PhoneIdSerializer

/**
 * Which phone an episode begins with, and what happened on a phone while it lay somewhere else.
 * Every later change of phone is a row of the story, see [StoryEvents.HANDOVER], so that a road can have its own.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class PhoneTurns(
    val phone: PhoneId,
    val holder: ContactId,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val away: List<Away> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val copies: List<Copy> = emptyList(),
) {
    /** The operations [from]..[to] came to [phone], or were sent from it, while nobody of the story held it for the player. */
    @Serializable
    public data class Away(
        val phone: PhoneId,
        val from: Int,
        val to: Int,
    ) {
        init {
            require(from in FIRST_OPERATION..to)
        }
    }

    /** Two operations deliver one message: the same words at the same minute, seen on two phones. */
    @Serializable
    public data class Copy(
        val first: Int,
        val again: Int,
    ) {
        init {
            require(first in FIRST_OPERATION until again)
        }
    }

    public fun away(operation: Int): Away? = away.firstOrNull { operation in it.from..it.to }

    public companion object {
        /**
         * Stored in [studio.script.model.ir.EpisodePack.tables]. No picture table: nobody taps for a line that was sent while the
         * phone lay away, so a block that moves would hand the tap of an old journal to another line.
         */
        public val TABLE: StoryTable<PhoneTurns> = StoryTable("phones", serializer())
    }
}

private const val FIRST_OPERATION = 0

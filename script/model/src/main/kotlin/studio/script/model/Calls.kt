@file:UseSerializers(ThreadIdSerializer::class, ContactIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.ThreadId

/** What an option does to a phone that is ringing in the player's hand. */
@Serializable
public enum class CallRole { Answer, Decline, Message, RingOut }

/** One call with one person. Its spoken lines are the items of [thread]. */
@Serializable
public data class CallDef(
    val thread: ThreadId,
    val with: ContactId,
    val writtenDurationSec: Int? = null,
)

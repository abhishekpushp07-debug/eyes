@file:UseSerializers(ContactIdSerializer::class, PhoneIdSerializer::class, ThreadIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.PhoneIdSerializer
import studio.script.model.PhoneProfile
import studio.script.model.ThreadIdSerializer

/** Every phone that the player ever holds. A title without this table is one phone and behaves as before. */
@Serializable
public data class PhonesTable(
    @Serializable(with = FrozenListSerializer::class)
    val devices: List<Device>,
) {
    init {
        require(devices.isNotEmpty() && devices.distinctBy { it.id }.size == devices.size)
        val threads = devices.flatMap { it.threads }
        require(threads.distinct().size == threads.size) { "A conversation lies on exactly one phone" }
    }

    public fun device(id: PhoneId): Device? = devices.firstOrNull { it.id == id }

    /** Null for what belongs to no phone, such as a scene. */
    public fun deviceOf(thread: ThreadId): Device? = devices.firstOrNull { thread in it.threads }

    public companion object {
        /** Stored in [studio.script.model.pack.TitlePack.tables]. */
        public val TABLE: StoryTable<PhonesTable> = StoryTable("phones", serializer())
    }
}

/**
 * One phone. The same two people may write to each other on two phones: these are two conversations with two ids.
 * [names] holds only the contacts that this phone has saved under another name than the cast gives them.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList") // One flat record in the pack, as the writer binds it.
public data class Device(
    val id: PhoneId,
    val owner: ContactId,
    @Serializable(with = FrozenListSerializer::class)
    val threads: List<ThreadId>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val skin: PhoneSkin = PhoneSkin.TOUCH,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val profile: PhoneProfile? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenMapSerializer::class)
    val names: Map<ContactId, String> = emptyMap(),
)

/** A keypad phone has no apps beside messages, calls and contacts, and its reader walks with keys. */
@Serializable
public enum class PhoneSkin { TOUCH, KEYPAD }

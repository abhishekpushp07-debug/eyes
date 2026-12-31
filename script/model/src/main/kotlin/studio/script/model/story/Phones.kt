@file:UseSerializers(ContactIdSerializer::class, PhoneIdSerializer::class, ThreadIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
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
    @SerialName("phone")
    @Serializable(with = FrozenListSerializer::class)
    val devices: List<Device>,
) {
    init {
        require(
            devices.isNotEmpty() && devices.distinctBy { it.id }.size == devices.size,
        ) { "Each phone has its own id" }
        // The id of a conversation begins with the phone it lies on, up to the first hyphen.
        require(devices.none { '-' in it.id.value }) { "The id of a phone is one word without a hyphen" }
        val threads = devices.flatMap { it.threads }
        require(threads.distinct().size == threads.size) { "A conversation lies on exactly one phone" }
        val folders = devices.flatMap { it.folders }
        require(folders.distinct().size == folders.size) { "A folder lies on exactly one phone" }
    }

    public fun device(id: PhoneId): Device? = devices.firstOrNull { it.id == id }

    /** Null for what belongs to no phone, such as a scene. */
    public fun deviceOf(thread: ThreadId): Device? = devices.firstOrNull { thread in it.threads }

    /** A folder that no phone names lies on the first one. */
    public fun deviceOfFolder(folder: String): Device = devices.firstOrNull { folder in it.folders } ?: devices.first()

    public companion object {
        /** Stored in [studio.script.model.pack.TitlePack.tables], which no episode counts: a new wallpaper restarts nothing. */
        public val TABLE: StoryTable<PhonesTable> = StoryTable("phones", serializer())
    }
}

/**
 * One phone. The same two people may write to each other on two phones: these are two conversations with two ids.
 * [threads] follow from the script, nobody types them. [names] holds only the contacts that this phone has saved under
 * another name than the cast gives them. A guest is somebody who holds this phone for a while without owning it.
 * [folders] are those of `files.toml` that lie on this phone, by their id.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList") // One flat record in the pack, as the writer binds it.
public data class Device(
    val id: PhoneId,
    val owner: ContactId,
    @Serializable(with = FrozenListSerializer::class)
    val threads: List<ThreadId> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val skin: PhoneSkin = PhoneSkin.TOUCH,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val profile: PhoneProfile? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenMapSerializer::class)
    @Words val names: Map<ContactId, String> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val guests: List<ContactId> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    @Words(false) val folders: List<String> = emptyList(),
)

/** A keypad phone has no apps beside messages, calls and contacts, and its reader walks with keys. */
@Serializable
public enum class PhoneSkin { TOUCH, KEYPAD }

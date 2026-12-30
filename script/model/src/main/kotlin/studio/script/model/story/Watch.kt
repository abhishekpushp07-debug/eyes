@file:UseSerializers(ContactIdSerializer::class, FlagExprSerializer::class, ThreadIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenSetSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList
import studio.script.model.frozenSet
import studio.script.model.ir.FlagExprSerializer
import studio.script.model.ir.SysEvent

/** The op of a row that was already true when the episode began. */
public const val BEFORE_EPISODE: Int = -1

/** By what road somebody reads along: a second device on the account, an app that was allowed to, the phone itself. */
@Serializable
public enum class WatchWay {
    @SerialName("linked")
    LINKED,

    @SerialName("granted")
    GRANTED,

    @SerialName("in-hand")
    IN_HAND,
}

/**
 * Somebody who is not in a conversation can read it. [through] is the person whose account or phone stands open: the
 * player can only find and cut what stands open on the phone in his hand, and any other shows itself by small signs.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
@ConsistentCopyVisibility
public data class WatchRule private constructor(
    val id: String,
    val reader: ContactId,
    val through: ContactId,
    @Serializable(with = FrozenSetSerializer::class)
    val threads: Set<ThreadId>,
    val way: WatchWay,
    /** The first op he reads. */
    val from: Int,
    /** The first op he no longer reads. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val until: Int? = null,
    /** Open only while this holds, so an answer can open the window or close it. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val given: FlagExpr? = null,
    /** Once open he can also scroll up to what was written before. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val past: Boolean = false,
) {
    public constructor(
        id: String,
        reader: ContactId,
        through: ContactId,
        threads: Collection<ThreadId>,
        way: WatchWay,
        from: Int = BEFORE_EPISODE,
        until: Int? = null,
        given: FlagExpr? = null,
        past: Boolean = false,
    ) : this(id, reader, through, threads.frozenSet(), way, from, until, given, past)

    /** Is he reading [thread] at this very op? */
    public fun openAt(
        thread: ThreadId,
        pc: Int,
        flags: Set<FlagId>,
    ): Boolean =
        thread in threads && pc >= from && (until == null || pc < until) && (given == null || given.holds(flags))
}

/** Every watcher of one episode. The table travels in the pack under [NAME]. */
@Serializable
@ConsistentCopyVisibility
public data class WatchTable private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val rules: List<WatchRule>,
) {
    public constructor(rules: Collection<WatchRule> = emptyList()) : this(rules.frozenList())

    /** Who reads [thread] at op [pc] beside the people in it. [flags] are those set before that op. */
    public fun readersOf(
        thread: ThreadId,
        pc: Int,
        flags: Set<FlagId> = emptySet(),
    ): Set<ContactId> = rules.filter { it.openAt(thread, pc, flags) }.mapTo(mutableSetOf()) { it.reader }.frozenSet()

    public companion object {
        public const val NAME: String = "watch"

        /** Signs only: the way that was taken stands in the answer, so a mended window leaves a running evening alone. */
        public val TABLE: StoryTable<WatchTable> = StoryTable(NAME, serializer(), picture = true)
    }
}

/** What the page of open devices calls one of them, and where it says it is. */
@Serializable
public data class DeviceName(
    val name: String,
    val place: String = "",
)

/** The names by the id of their rule. They only look different, so a new word for one breaks no saved game. */
@Serializable
public data class DeviceNames(
    val device: Map<String, DeviceName> = emptyMap(),
) {
    public companion object {
        public val TABLE: StoryTable<DeviceNames> = StoryTable("devices", serializer(), picture = true)
    }
}

/** Whether it takes its place in the chat like a message, so that a sign on the message before it is gone. */
public fun SysEvent.comesOnTheLine(): Boolean = kind.substringBefore('.') !in states && kind !in notices

private val states = setOf("presence", "typing", "watch", "fact")
private val notices = setOf("reminder", "app.notice", "banners")

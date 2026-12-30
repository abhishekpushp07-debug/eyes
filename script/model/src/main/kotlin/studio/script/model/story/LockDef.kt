package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.PhoneId
import studio.script.model.FrozenListSerializer
import studio.script.model.PhoneIdSerializer
import studio.script.model.frozenList
import studio.script.model.ir.Target

private const val LOCK = "lock"
private const val ONE = 1
private const val FIRST_LINE = 0

/** The glass of a lock: how many keys it wants, and where fingers have been. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@ConsistentCopyVisibility
public data class LockPad private constructor(
    val kind: Kind,
    /** Digits show how many they want. For a pattern on clean glass this is the writer's secret. */
    val length: Int,
    /** All keys of the code that the glass gives away, ascending; a key named twice shines more. Empty: clean glass. */
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(NEVER)
    val marks: List<Int> = emptyList(),
) {
    /** Marks are sorted here, so that their order can never tell the order of the code. */
    public constructor(kind: Kind, length: Int, marks: Collection<Int>) : this(kind, length, marks.sorted())

    @Serializable
    public enum class Kind {
        @SerialName("digits")
        DIGITS,

        /** Dots of a three by three grid, numbered 1 to 9 like the keys of a telephone. */
        @SerialName("pattern")
        PATTERN,

        ;

        public val keys: IntRange get() = if (this == DIGITS) FIRST_DIGIT..LAST_KEY else FIRST_DOT..LAST_KEY
    }

    /**
     * Whether fingers can enter this code here. It says nothing about the right one. A pattern of any length from
     * [SHORTEST] is a try: a real phone does not tell how many dots it waits for, and neither does this one.
     */
    public fun takes(code: String): Boolean {
        val typed = code.map { it - '0' }
        if (!typed.all { it in kind.keys }) return false
        return if (kind == Kind.DIGITS) typed.size == length else typed.size >= SHORTEST && drawn(typed)
    }

    private fun drawn(dots: List<Int>): Boolean =
        dots.withIndex().all { (index, dot) ->
            val before = dots.take(index)
            val crossed = before.lastOrNull()?.let { between(it, dot) }
            dot !in before && (crossed == null || crossed in before)
        }

    internal fun fault(): String? {
        val bad = marks.firstOrNull { it !in kind.keys }
        val named = kind.name.lowercase()
        return when {
            length !in SHORTEST..LONGEST -> "length = $length must be $SHORTEST to $LONGEST"
            bad != null -> "marks holds $bad, but the keys of a $named lock are ${kind.keys.first} to ${kind.keys.last}"
            marks.size > length -> "marks holds ${marks.size} keys for a code of $length"
            marks != marks.sorted() -> "marks must ascend, their order would tell the order of the code"
            kind == Kind.PATTERN && marks.isNotEmpty() -> patternFault()
            else -> null
        }
    }

    private fun patternFault(): String? {
        val again = marks.firstOrNull { dot -> marks.count { it == dot } > ONE }
        return when {
            again != null -> "marks holds dot $again twice, but a finger passes each dot once"
            marks.size < length -> "marks holds ${marks.size} dots, name all $length of the pattern or none"
            marks.none { drawable(listOf(it)) } -> "no finger draws marks = $marks, it would cross ${crossed()} too"
            else -> null
        }
    }

    /** Whether a finger that came this way can still reach every other mark without a dot that shines not. */
    private fun drawable(way: List<Int>): Boolean =
        way.size == marks.size || (marks - way.toSet()).any { drawn(way + it) && drawable(way + it) }

    private fun crossed(): String =
        marks
            .flatMap { from -> marks.mapNotNull { between(from, it) } }
            .distinct()
            .minus(marks.toSet())
            .sorted()
            .joinToString(" or ")

    public companion object {
        public const val SHORTEST: Int = 4
        private const val LONGEST = 9
        private const val FIRST_DIGIT = 0
        private const val FIRST_DOT = 1
        private const val LAST_KEY = 9
        private const val SIDE = 3
        private const val HALF = 2
        private const val EVEN = 0

        /** The dot that a straight stroke between two dots of the grid cannot miss. */
        public fun between(
            from: Int,
            to: Int,
        ): Int? {
            val rows = (from - FIRST_DOT) / SIDE + (to - FIRST_DOT) / SIDE
            val columns = (from - FIRST_DOT) % SIDE + (to - FIRST_DOT) % SIDE
            return ((from + to) / HALF).takeIf { from != to && rows % HALF == EVEN && columns % HALF == EVEN }
        }
    }
}

/**
 * `[[lock]]`: one lock and what stands behind it. The answer is not here: like every answer it is the target of an
 * option, so that nothing that draws a lock can read it.
 */
@Suppress("LongParameterList")
@Serializable
public data class LockDef(
    @Words(false) val id: String,
    val pad: LockPad,
    /** Story minutes that a wrong try takes from the examination. */
    val minutes: Int,
    val before: Door,
    /** The question that asks for the code. */
    val at: StoryLine,
    /** What tells the player the code. The compiler holds it against the story; no pack may know the way to the code. */
    @property:WriterOnly
    val clues: List<Target> = emptyList(),
) {
    public val ask: Int get() = at.pc

    /** Typed as `{ phone = "found" }`, `{ folder = "bills" }` or `{ album = "trips" }`. */
    @Serializable(with = DoorSerializer::class)
    public sealed interface Door {
        public data class Phone(
            val id: PhoneId,
        ) : Door

        public data class Folder(
            val id: String,
        ) : Door

        public data class Album(
            val id: String,
        ) : Door
    }

    internal fun fault(): String? =
        when {
            !id.isLine() -> "id must be one line of text"
            minutes !in VISIT -> "minutes = $minutes must be 1 to 1440, so that a guess is neither free nor the end"
            ask < FIRST_LINE -> "at must point to a question of this episode"
            !before.isNamed() -> "before must name its folder or album in one line of text"
            else -> pad.fault()
        }
}

private fun LockDef.Door.isNamed(): Boolean =
    when (this) {
        is LockDef.Door.Phone -> true
        is LockDef.Door.Folder -> id.isLine()
        is LockDef.Door.Album -> id.isLine()
    }

/** The locks of one episode. Table `lock` of its pack. */
@Serializable
@ConsistentCopyVisibility
public data class LockTable private constructor(
    @SerialName("lock")
    @Serializable(with = FrozenListSerializer::class)
    val locks: List<LockDef>,
) {
    public constructor(locks: Collection<LockDef>) : this(locks.frozenList())

    /** The lock that the question at this operation asks about. */
    public fun at(ask: Int): LockDef? = locks.firstOrNull { it.ask == ask }

    public fun faults(): List<RowFault> =
        locks.faults(LOCK, LockDef::fault) +
            locks.repeated(LOCK, LockDef::id) { "id = \"${it.id}\" is taken, give each lock its own" } +
            locks.repeated(LOCK, LockDef::before) { "another lock already stands there, one thing has one lock" } +
            locks.repeated(LOCK, LockDef::ask) { "another lock already asks this question" }

    public companion object {
        /** A picture table: the right code is an answer of the question, so nothing here decides what opens. */
        public val TABLE: StoryTable<LockTable> =
            wholeTable(LOCK, serializer(), LockTable::faults, picture = true)
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private class DoorKeys(
    @Serializable(with = PhoneIdSerializer::class)
    @EncodeDefault(NEVER)
    val phone: PhoneId? = null,
    @EncodeDefault(NEVER) @Words(false) val folder: String? = null,
    @EncodeDefault(NEVER) @Words(false) val album: String? = null,
)

internal object DoorSerializer : KSerializer<LockDef.Door> {
    private val keys = DoorKeys.serializer()
    override val descriptor: SerialDescriptor = keys.descriptor

    override fun serialize(
        encoder: Encoder,
        value: LockDef.Door,
    ): Unit =
        keys.serialize(
            encoder,
            when (value) {
                is LockDef.Door.Phone -> DoorKeys(phone = value.id)
                is LockDef.Door.Folder -> DoorKeys(folder = value.id)
                is LockDef.Door.Album -> DoorKeys(album = value.id)
            },
        )

    override fun deserialize(decoder: Decoder): LockDef.Door {
        val typed = keys.deserialize(decoder)
        val named =
            listOfNotNull(
                typed.phone?.let(LockDef.Door::Phone),
                typed.folder?.let(LockDef.Door::Folder),
                typed.album?.let(LockDef.Door::Album),
            )
        return named.singleOrNull()
            ?: throw SerializationException("[[lock]] before must name one phone, one folder or one album")
    }
}

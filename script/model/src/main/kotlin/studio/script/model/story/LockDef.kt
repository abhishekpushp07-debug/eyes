package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.PhoneId
import studio.script.model.FrozenListSerializer
import studio.script.model.PhoneIdSerializer
import studio.script.model.frozenList

private const val LOCK = "lock"
private const val ONE = 1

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
            else -> null
        }
    }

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
 * One lock and what stands behind it. The answer is not here: like every answer it is the target of an option, so
 * that nothing that draws a lock can read it.
 */
@Serializable
public data class LockDef(
    val id: String,
    val pad: LockPad,
    /** Story minutes that a wrong try takes from the examination. */
    val minutes: Int,
    val before: Door,
    /** The operation that asks for the code. */
    val ask: Int,
) {
    @Serializable
    public sealed interface Door {
        @Serializable
        @SerialName("phone")
        public data class Phone(
            @Serializable(with = PhoneIdSerializer::class)
            val id: PhoneId,
        ) : Door

        @Serializable
        @SerialName("folder")
        public data class Folder(
            val id: String,
        ) : Door

        @Serializable
        @SerialName("album")
        public data class Album(
            val id: String,
        ) : Door
    }

    internal fun fault(): String? =
        when {
            !id.isLine() -> "id must be one line of text"
            minutes < ONE -> "minutes = $minutes makes a guess free, a wrong try must take 1 or more"
            else -> pad.fault()
        }
}

/** The locks of one episode. Table `lock` of its pack. */
@Serializable
@ConsistentCopyVisibility
public data class LockTable private constructor(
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
        public val TABLE: StoryTable<LockTable> = wholeTable(LOCK, serializer(), LockTable::faults)
    }
}

package studio.panel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.LocalDate

/** A day of the player's own calendar, counted from 1970. There is no finer time in anything that is written down. */
@JvmInline
@Serializable(with = DayAsDate::class)
public value class PanelDay(
    public val number: Int,
) : Comparable<PanelDay> {
    override fun compareTo(other: PanelDay): Int = number.compareTo(other.number)

    /** `2026-12-29`. */
    override fun toString(): String = LocalDate.ofEpochDay(number.toLong()).toString()
}

internal object DayAsDate : KSerializer<PanelDay> {
    private const val DATE_SIGNS = 10
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("PanelDay", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: PanelDay,
    ): Unit = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): PanelDay {
        val date = decoder.decodeString()
        if (date.length != DATE_SIGNS) throw SerializationException("Not a day")
        return try {
            PanelDay(LocalDate.parse(date).toEpochDay().toInt())
        } catch (problem: DateTimeException) {
            throw SerializationException("Not a day", problem)
        }
    }
}

/**
 * A place in the story: an episode and the index of an operation in it, never its words. The [edition] says which shape
 * of the episode the index was counted in, so that a later build is never blamed for a line of an earlier one. A changed
 * wording keeps the edition, an added or removed line does not.
 */
@Serializable
public data class PanelLine(
    val season: Int,
    val episode: Int,
    val line: Int,
    val edition: Int,
)

/** One thing that happened while a player played. Nothing here can hold a minute, a name or a word of the story. */
@Serializable
public sealed interface PanelRecord {
    public val at: PanelLine

    /** The day it was written down. */
    public val day: PanelDay

    /** The phone was put away in the middle of an episode. Whether that was a stop only the return can tell. */
    @Serializable
    @SerialName("left")
    public data class Left(
        override val at: PanelLine,
        override val day: PanelDay,
    ) : PanelRecord

    /** He came back to a line he had stopped at. A stop for good is never written: the reader concludes it. */
    @Serializable
    @SerialName("stop")
    public data class Stop(
        override val at: PanelLine,
        override val day: PanelDay,
        val away: Away,
    ) : PanelRecord

    /** A miss. [option] is there only when a listed one was taken; [nth] counts the misses at this question. */
    @Serializable
    @SerialName("miss")
    public data class Miss(
        override val at: PanelLine,
        override val day: PanelDay,
        val how: MissKind,
        val nth: Int,
        val option: Int? = null,
    ) : PanelRecord

    /**
     * He got past a question. [hint] is the number of the last hint that was open before the right answer, and zero when
     * none was needed. A question that takes any answer is solved by any.
     */
    @Serializable
    @SerialName("solved")
    public data class Solved(
        override val at: PanelLine,
        override val day: PanelDay,
        val hint: Int,
    ) : PanelRecord

    /** "This lost me." The tap alone is the report; a reason is a gift. */
    @Serializable
    @SerialName("lost")
    public data class Lost(
        override val at: PanelLine,
        override val day: PanelDay,
        val why: LostWhy? = null,
    ) : PanelRecord

    /** One of the three questions after an episode. Without an [answer] he passed it by, and is not asked again. */
    @Serializable
    @SerialName("answer")
    public data class Answer(
        override val at: PanelLine,
        override val day: PanelDay,
        val question: AfterQuestion,
        val answer: AfterAnswer? = null,
    ) : PanelRecord {
        init {
            require(answer == null || answer.to == question)
        }
    }

    /** Something of ours broke, and he had no part in it. Where he was then, never what the program said about it. */
    @Serializable
    @SerialName("broken")
    public data class Broken(
        override val at: PanelLine,
        override val day: PanelDay,
        val how: BrokenHow,
    ) : PanelRecord

    @Serializable
    @SerialName("finished")
    public data class Finished(
        override val at: PanelLine,
        override val day: PanelDay,
    ) : PanelRecord
}

@Serializable
public enum class Away {
    @SerialName("day")
    DAY,

    @SerialName("longer")
    LONGER,
}

@Serializable
public enum class BrokenHow {
    /** The app fell over. The line is the one at which he could go on. */
    @SerialName("fell")
    FELL,

    /** He had to begin the episode again, because the build had changed under him. */
    @SerialName("restarted")
    RESTARTED,

    /** His save could not be read, and an older copy of it took its place. */
    @SerialName("backup")
    BACKUP,
}

@Serializable
public enum class MissKind {
    @SerialName("option")
    OPTION,

    @SerialName("tool")
    TOOL,

    @SerialName("proof")
    PROOF,

    @SerialName("typed")
    TYPED,
}

@Serializable
public enum class LostWhy {
    @SerialName("who")
    WHO,

    @SerialName("what to do")
    WHAT_TO_DO,

    @SerialName("too much")
    TOO_MUCH,

    @SerialName("not believed")
    NOT_BELIEVED,
}

@Serializable
public enum class AfterQuestion {
    /** Would you open the next day tonight? */
    @SerialName("next tonight")
    NEXT_TONIGHT,

    @SerialName("hardest")
    HARDEST,

    /** One thing you will remember. The words themselves are [PanelWords] and lie elsewhere. */
    @SerialName("remember")
    REMEMBER,
}

@Serializable
public enum class AfterAnswer(
    public val to: AfterQuestion,
) {
    @SerialName("yes")
    YES(AfterQuestion.NEXT_TONIGHT),

    @SerialName("maybe")
    MAYBE(AfterQuestion.NEXT_TONIGHT),

    @SerialName("no")
    NO(AfterQuestion.NEXT_TONIGHT),

    @SerialName("who is who")
    PEOPLE(AfterQuestion.HARDEST),

    @SerialName("what to do")
    TASK(AfterQuestion.HARDEST),

    @SerialName("too much at once")
    PACE(AfterQuestion.HARDEST),

    @SerialName("believing it")
    BELIEF(AfterQuestion.HARDEST),

    @SerialName("nothing")
    NOTHING(AfterQuestion.HARDEST),

    @SerialName("wrote something")
    WROTE(AfterQuestion.REMEMBER),
}

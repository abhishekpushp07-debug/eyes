package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.PhoneIdSerializer
import studio.script.model.frozenList

private const val CHAT = 3
private const val PAPER = 2
private const val PICTURE = 1
private const val FREE = 0
private const val EXAM = "exam"

/**
 * Story minutes that the first look at a thing takes. Looking again is free. Always written into the pack: a later
 * engine with other defaults must replay an old save minute for minute.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class LookCost(
    @EncodeDefault val chat: Int = CHAT,
    @EncodeDefault val paper: Int = PAPER,
    @EncodeDefault val picture: Int = PICTURE,
) {
    internal fun all(): List<Int> = listOf(chat, paper, picture)
}

/** `[[exam]]`: the terms on which somebody else's phone lies in the player's hand. */
@OptIn(ExperimentalSerializationApi::class)
@Suppress("LongParameterList")
@Serializable
public data class Exam(
    @Serializable(with = PhoneIdSerializer::class)
    val phone: PhoneId,
    /** One purse for looks and wrong tries. Null: the phone stays as long as the story leaves it here. */
    @EncodeDefault(NEVER) val minutes: Int? = null,
    @EncodeDefault val cost: LookCost = LookCost(),
    /** What is written on the bag. The player reads it. */
    @EncodeDefault(NEVER) @Words val note: String? = null,
    /** Whoever answers for the phone and may read the custody page later. */
    @Serializable(with = ContactIdSerializer::class)
    @EncodeDefault(NEVER)
    val custodian: ContactId? = null,
    /** False: the owner's lock screen says who wrote and how often, and keeps the words to itself. */
    @EncodeDefault(NEVER) val previews: Boolean = true,
) {
    internal fun fault(): String? =
        when {
            minutes != null && minutes !in VISIT -> "minutes = $minutes must be 1 to 1440, or left out for no limit"
            cost.all().any { it !in FREE..VISIT.last } -> "chat, paper and picture must be 0 to 1440"
            note?.isLine() == false -> "note must be one line of text"
            else -> null
        }
}

/** The examinations of one episode. Table `exam` of its pack. */
@Serializable
@ConsistentCopyVisibility
public data class ExamTable private constructor(
    @SerialName("exam")
    @Serializable(with = FrozenListSerializer::class)
    val exams: List<Exam>,
) {
    public constructor(exams: Collection<Exam>) : this(exams.frozenList())

    /** Null: this phone is in the player's hand as his own, or as nobody's business. */
    public fun of(phone: PhoneId): Exam? = exams.firstOrNull { it.phone == phone }

    public fun faults(): List<RowFault> =
        exams.faults(EXAM, Exam::fault) +
            exams.repeated(EXAM, Exam::phone) { "phone ${it.phone} has an examination already, keep one row" }

    public companion object {
        /** A picture table: a save keeps what was looked at, and the end of the time as an input. The terms are only read. */
        public val TABLE: StoryTable<ExamTable> =
            wholeTable(EXAM, serializer(), ExamTable::faults, picture = true)
    }
}

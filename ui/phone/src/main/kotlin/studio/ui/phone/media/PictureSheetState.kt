package studio.ui.phone.media

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.story.PictureFacts
import studio.script.model.story.PictureFacts.Field
import studio.script.model.words.P58Words

/** One line of the sheet. A null value is a line on which the file is silent, and the sheet says so. */
public data class SheetLine(
    val field: Field,
    val label: String,
    val value: String?,
)

/** A message that brought this picture to the phone. */
public class SheetOrigin(
    public val label: String,
    public val open: () -> Unit,
)

/** Always five lines in the same order. The sheet never compares two of them: the gap is the player's to see. */
public data class PictureSheetState(
    val lines: PersistentList<SheetLine>,
    val origins: PersistentList<SheetOrigin> = persistentListOf(),
)

public fun pictureSheetState(
    facts: PictureFacts,
    words: Lexicon,
    origins: List<SheetOrigin> = emptyList(),
): PictureSheetState {
    val lines =
        Field.entries.map { field ->
            when (field) {
                Field.MADE -> SheetLine(field, words.text(P58Words.MADE), facts.made?.let(words::moment))
                Field.SENT -> SheetLine(field, words.text(P58Words.SENT), facts.sent?.let(words::moment))
                Field.DEVICE -> SheetLine(field, words.text(P58Words.DEVICE), facts.device)
                Field.PLACE -> SheetLine(field, words.text(P58Words.PLACE), facts.place)
                Field.EDITED -> SheetLine(field, words.text(P58Words.EDITED), facts.edited?.let(words::answer))
            }
        }
    return PictureSheetState(lines.toPersistentList(), origins.toPersistentList())
}

/** The whole date on every line, also when both days are the same. A date that only appears on a strange day is a hint. */
private fun Lexicon.moment(at: StoryInstant): String =
    text(P58Words.MOMENT, "date" to at.date.format().padStart(DATE), "time" to at.clock.format())

private fun Lexicon.answer(yes: Boolean): String = text(if (yes) P58Words.YES else P58Words.NO)

/** What a press on a line can do now. The owner of the picture turns a field into the answer of the story. */
public class SheetAnswers internal constructor(
    /** The open question and the picture, by name. What the phone has asked about one line comes back only for this. */
    internal val asks: String?,
    private val attach: (Field) -> (() -> Boolean)?,
    private val answer: ((Field) -> Boolean)?,
) {
    public constructor(
        attach: (Field) -> (() -> Boolean)? = { null },
        answer: ((Field) -> Boolean)? = null,
    ) : this(null, attach, answer)

    /** An open argument comes first. When its offer has expired the press does nothing, it never answers the story. */
    internal fun press(line: SheetLine): (() -> Boolean)? {
        if (line.value == null) return null
        return attach(line.field) ?: answer?.let { send -> { send(line.field) } }
    }
}

/** The five labels stand beside or above together, so that the digits of made and sent never leave their column. */
internal fun labelsBeside(
    width: Float,
    em: Float,
): Boolean = width >= em * BESIDE

// "22 Feb 2028". A day of one digit keeps the place of the other.
private const val DATE = 11

// A third for the label, two thirds for eighteen typed characters and the space between.
private const val BESIDE = 18

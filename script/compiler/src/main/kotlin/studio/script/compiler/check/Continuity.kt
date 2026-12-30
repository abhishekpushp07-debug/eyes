package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.io.path.useLines
import kotlin.math.abs

/**
 * What the story says in two places agrees: how a name is spelled, which weekday a date is, when a call came, whose hand
 * a phone is in. Only warnings, for people in stories lie. `# MEANT: why` above a line says that it does so on purpose.
 */
internal object Continuity : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val lines = input.tree.episodes.flatMap { it.said(input) }
        val found =
            Names(input.source, lines).slips() + lines.flatMap { wrongDays(it, input.source) } +
                Calls(input, lines).slips() + borrowed(input)
        val meant = input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() }
        return found.filterNot { it.ref in meant }
    }

    /** The owner writes by name on his phone while a guest has it. What was sent before that, also in an AWAY, is his. */
    private fun borrowed(input: SeasonInput): List<Problem> {
        val phones = input.source.phones ?: return emptyList()
        val stories = input.tree.episodes.associate { it.number to it.story }
        // As the writer typed them: on his own phone the owner has become ME by now.
        return SeasonAssembler.scripts(input.source, input.tree.season).flatMap { episode ->
            val messages = episode.items.filterIsInstance<Item.Message>()
            messages.mapNotNull { message ->
                val turn = stories[episode.number]?.let { phones.turnAt(it, message.ref.line) }
                turn
                    ?.takeIf { it.holder != it.device.owner && phones.owns(it.device, message.who) }
                    ?.slip(message, input.tree.resolved.times)
            }
        }
    }

    private fun Turn.slip(
        message: Item.Message,
        times: Map<SourceRef, StoryInstant>,
    ): Problem? {
        val at = times[message.ref] ?: return null
        val since = times[note.ref]?.takeIf { at >= it } ?: return null
        val slip = "${message.who} writes at ${at.clock} on a phone that ${note.who} has had since ${since.clock}"
        return clash(ProblemCode.STORY_PHONE_NOT_HELD, slip, message.ref, note.ref)
    }
}

internal const val MEANT = "If it is meant, write '# MEANT: why' above it."

/** The lines under a `# MEANT: why`, each question with its answers. */
internal fun SeasonEpisode.meant(): List<SourceRef?> {
    val refs = story.notes<StoryNote.Meant>().map { it.item }
    val answers =
        ast
            ?.items
            .orEmpty()
            .filterIsInstance<Item.Choice>()
            .filter { it.ref in refs }
            .flatMap { it.options }
    return refs + answers.map { it.ref }
}

/** Something the player can read, with the day it stands on and who wrote it. */
internal class Said(
    val text: String,
    val ref: SourceRef,
    val day: StoryDate,
    val by: ContactId?,
)

/** Two places disagree, and only the writer knows which one is right. So both are named, [other] in the sentence. */
internal fun clash(
    code: ProblemCode,
    message: String,
    ref: SourceRef,
    other: SourceRef,
): Problem {
    val place = "${other.file}:${other.line}"
    return Problem(code, Severity.WARNING, "$message ($place). $MEANT", ref)
}

internal fun SeasonEpisode.said(input: SeasonInput): List<Said> {
    val episode = ast ?: return emptyList()
    val resolved = input.tree.resolved
    var day = episode.date
    return episode.items.flatMap { item ->
        day = resolved.times[item.ref]?.date ?: day
        item.texts().map { (text, ref) -> Said(text, ref, day, resolved.speakers[ref]) }
    }
}

private fun Item.texts(): List<Pair<String, SourceRef>> =
    when (this) {
        is Item.Message -> listOf(text to ref)
        is Item.Event -> listOf(text to ref)
        is Item.Notif -> listOf(text to ref)
        is Item.LedgerLine -> listOf(text to ref)
        is Item.Pin -> listOf("$title. $description" to ref)
        is Item.Choice -> options.map { "${it.label}. ${it.outcome}" to it.ref } + (prompt to ref)
        is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen, is Item.BranchClose -> emptyList()
    }

private const val WEEKDAY =
    "(?<weekday>Mon|Tue|Tues|Wed|Thu|Thur|Thurs|Fri|Sat|Sun|(?:Mon|Tues|Wednes|Thurs|Fri|Satur|Sun)day)"
private const val MONTH =
    "(?<month>Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|June?|July?|Aug(?:ust)?|Sept?(?:ember)?|" +
        "Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)"
private const val DAY = """(?<day>\d{1,2})(?:st|nd|rd|th)?"""
private const val YEAR = """(?:,? (?<year>\d{4}))?\b"""
private const val LETTERS = 3

/** `Monday, 3 January 2030`, `Monday January 3rd` and `3 Jan 2030 (Mon)`. */
private val dated =
    listOf(
        Regex("""\b$WEEKDAY,? (?:the )?$DAY (?:of )?$MONTH\b$YEAR"""),
        Regex("""\b$WEEKDAY,? $MONTH $DAY\b$YEAR"""),
        Regex("""\b$DAY $MONTH\b$YEAR,? \(?$WEEKDAY\b"""),
    )

private fun wrongDays(
    said: Said,
    source: TitleSource,
): List<Problem> =
    dated.flatMap { it.findAll(said.text) }.mapNotNull { found ->
        val part = { name: String -> found.groups[name]?.value.orEmpty() }
        val date = near(said.day, "${part("day")} ${part("month").take(LETTERS)}", part("year"))
        val right = date?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        if (right == null || right.startsWith(part("weekday").take(LETTERS))) return@mapNotNull null
        val message = "'${found.value}': by the date of the chapter that day of ${date.year} is a $right"
        clash(ProblemCode.STORY_DATE_CLASH, message, said.ref, source.heading(said.ref.file))
    }

/** The first line of a chapter that holds anything is its heading. */
private fun TitleSource.heading(file: String): SourceRef =
    SourceRef(file, titleDir.resolve(file).useLines { lines -> lines.indexOfFirst { it.isNotBlank() } }.inc())

/** A date without a year is the one nearest to the day it is said on. */
private fun near(
    today: StoryDate,
    date: String,
    year: String,
): LocalDate? {
    val years = if (year.isEmpty()) today.year.dec()..today.year.inc() else year.toInt()..year.toInt()
    val said = LocalDate.of(today.year, today.month, today.day).toEpochDay()
    return years
        .mapNotNull { StoryDate.parse("$date $it").getOrNull() }
        .map { LocalDate.of(it.year, it.month, it.day) }
        .minByOrNull { abs(it.toEpochDay() - said) }
}

package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.StoryNote
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/**
 * What the story says in two places agrees: how a name is spelled, which weekday a date is, when a call came, whose hand
 * a phone is in. Only warnings, for people in stories lie. `# MEANT: why` above a line says that it does so on purpose.
 */
internal object Continuity : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val cast = input.source.cast
        val lines = input.tree.episodes.flatMap { it.said(input) }
        val found =
            Names(cast, lines).slips() + lines.flatMap(::wrongDays) + Calls(input, lines).slips() + writers(input)
        val meant = input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() }
        return found.filterNot { it.ref in meant }
    }

    private fun SeasonEpisode.meant(): List<SourceRef?> {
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

    /** A message cannot come from someone whose phone the player holds, nor from a phone that lies away. */
    private fun writers(input: SeasonInput): List<Problem> =
        input.tree.episodes.flatMap { episode ->
            episode.ast?.items.orEmpty().filterIsInstance<Item.Message>().mapNotNull { message ->
                val at =
                    input.tree.resolved.times[message.ref]
                        ?.clock
                val wrong =
                    when {
                        at == null -> null
                        message.me -> episode.away(message, at)
                        else -> episode.held(message, at, input)
                    }
                wrong?.let { clash(ProblemCode.STORY_PHONE_NOT_HELD, it, message.ref) }
            }
        }

    private fun SeasonEpisode.away(
        message: Item.Message,
        at: StoryClock,
    ): String? {
        val away = story.notes<StoryNote.Away>().find { message.ref.line in it.lines }?.note
        if (away == null || away.from.until(at) > away.from.until(away.to)) return null
        return "Written at $at on a phone that lay away from ${away.from} to ${away.to}."
    }

    /** Minutes to [later], past midnight too. */
    private fun StoryClock.until(later: StoryClock) = (later.minuteOfDay - minuteOfDay).mod(MINUTES_PER_DAY)

    private fun SeasonEpisode.held(
        message: Item.Message,
        at: StoryClock,
        input: SeasonInput,
    ): String? {
        val phone = story.phoneAt(message.ref.line)?.note
        val from = phone?.from ?: return null
        val writer = input.tree.resolved.speakers[message.ref]
        if (at.minuteOfDay < from.minuteOfDay || writer !=
            input.source.cast
                .resolve(phone.who)
                ?.id
        ) {
            return null
        }
        return "${phone.who} writes at $at, but the player has held that phone since $from."
    }
}

/** Something the player can read, with the day it stands on and who wrote it. */
internal class Said(
    val text: String,
    val ref: SourceRef,
    val day: StoryDate,
    val by: ContactId?,
)

internal fun clash(
    code: ProblemCode,
    message: String,
    ref: SourceRef,
): Problem = Problem(code, Severity.WARNING, "$message If it is meant, write '# MEANT: why' above it.", ref)

private fun SeasonEpisode.said(input: SeasonInput): List<Said> {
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
private const val MINUTES_PER_DAY = 1440

/** `Monday, 3 January 2030`, `Monday January 3rd` and `3 Jan 2030 (Mon)`. */
private val dated =
    listOf(
        Regex("""\b$WEEKDAY,? (?:the )?$DAY (?:of )?$MONTH\b$YEAR"""),
        Regex("""\b$WEEKDAY,? $MONTH $DAY\b$YEAR"""),
        Regex("""\b$DAY $MONTH\b$YEAR,? \(?$WEEKDAY\b"""),
    )

private fun wrongDays(said: Said): List<Problem> =
    dated.flatMap { it.findAll(said.text) }.mapNotNull { found ->
        val part = { name: String -> found.groups[name]?.value.orEmpty() }
        val date = near(said.day, "${part("day")} ${part("month").take(LETTERS)}", part("year"))
        val right = date?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        if (right == null || right.startsWith(part("weekday").take(LETTERS))) return@mapNotNull null
        clash(ProblemCode.STORY_DATE_CLASH, "'${found.value}': that day of ${date.year} is a $right.", said.ref)
    }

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

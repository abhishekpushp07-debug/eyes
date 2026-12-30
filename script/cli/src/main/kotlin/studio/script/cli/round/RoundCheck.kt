package studio.script.cli.round

import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.panel.round.OwnersWord
import studio.panel.round.Round
import studio.panel.round.StandInRow
import studio.panel.round.StandIns
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.PanelCall
import studio.script.cli.Refusal
import studio.script.cli.SUCCESS
import studio.script.cli.TitleFolder
import studio.script.cli.USAGE
import studio.script.cli.refuse
import studio.script.compiler.emit.Lack
import java.time.LocalDate

/** What a correction costs whoever stands in the middle of an evening: the build he holds, and the one he would get. */
internal typealias Corrections = (earlier: TitleFolder, now: TitleFolder) -> List<RoundFinding>

/** What lies beside the title. Null stands for what is not there, and then the part that needs it was not run. */
internal class RoundThings(
    val robots: String? = null,
    val book: PanelBook? = null,
    val languages: List<LanguageTable> = emptyList(),
    /** The build that the players of the round before this one hold. */
    val earlier: TitleFolder? = null,
    val corrections: Corrections? = null,
)

/** Everything that stands in the way of a round, all at once. It never stops at the first thing it finds. */
internal class RoundCheck(
    private val round: Round,
    private val things: RoundThings,
    private val today: PanelDay,
) {
    private val story = round.story

    /** One answer for each [RoundPart], in their order. [title] refuses when there is nothing that could be played. */
    fun answers(title: () -> RoundTitle): List<RoundAnswer> {
        val ofTitle =
            try {
                val read = title()
                listOf(
                    robots(read),
                    corrections(read),
                    RoundAnswer.Ran(RoundPart.PLACEHOLDERS, placeholders(read)),
                    RoundAnswer.Ran(RoundPart.LANGUAGES, round.people.languages.mapNotNull { language(it, read) }),
                    RoundAnswer.Ran(RoundPart.LATER, emptyList()),
                )
            } catch (refusal: Refusal) {
                val why = RoundFinding(Clears.WRITER, refusal.message.orEmpty())
                RoundPart.entries.filter { it < RoundPart.LATER }.map {
                    RoundAnswer.NotRun(it, Clears.WRITER, "there is no title to look at yet")
                } + RoundAnswer.Ran(RoundPart.LATER, listOf(why))
            }
        return ofTitle + doors() + RoundAnswer.Ran(RoundPart.DAYS, days())
    }

    private fun robots(title: RoundTitle): RoundAnswer {
        val report = things.robots?.let(RobotsReport::read)
        val not =
            when {
                things.robots == null -> "there is no ${RobotsReport.FILE} here"
                report == null -> "${RobotsReport.FILE} cannot be read"
                else -> {
                    val why =
                        report.notOf(title, story.through)
                            ?: return RoundAnswer.Ran(RoundPart.ROBOTS, report.findings)
                    "${RobotsReport.FILE} $why"
                }
            }
        // The robots count the episodes of the whole title, and a round those of its season.
        val again = "studioc sim ${story.title} --through ${title.released.episodes.size} --out <round folder>"
        return RoundAnswer.NotRun(RoundPart.ROBOTS, Clears.US, "$not. `$again` writes it")
    }

    /** Before the first round nobody stands in the middle of anything. */
    private fun corrections(title: RoundTitle): RoundAnswer {
        val after = round.after ?: return RoundAnswer.Ran(RoundPart.CORRECTIONS, emptyList())
        val compare =
            things.corrections
                ?: return RoundAnswer.NotRun(RoundPart.CORRECTIONS, Clears.US, "two builds cannot be compared yet")
        val earlier =
            things.earlier
                ?: return RoundAnswer.NotRun(
                    RoundPart.CORRECTIONS,
                    Clears.OWNER,
                    "say $AFTER with the build of round $after",
                )
        return RoundAnswer.Ran(RoundPart.CORRECTIONS, compare(earlier, title.released.folder))
    }

    private fun placeholders(title: RoundTitle): List<RoundFinding> {
        val open = StandIns(story, title.met.standIns()).open.map(::standIn)
        val others =
            title.met.filter { (_, thing) -> thing.episode <= story.through }.flatMap { (need, thing) ->
                (need.lacks - setOf(Lack.FILE, Lack.STAND_IN)).map { lack ->
                    val who = if (lack == Lack.WORDS) Clears.WRITER else Clears.US
                    RoundFinding(who, "${place(thing.episode)}: ${thing.kind} ${thing.asset} ${lack.says}")
                }
            }
        return open + others
    }

    private fun standIn(row: StandInRow): RoundFinding {
        val what = row.standIn.run { "${place(episode)}: $kind $asset" }
        val digest = row.standIn.digest ?: return RoundFinding(Clears.US, "$what has no file, so nobody can look at it")
        val why = if (row.word == OwnersWord.NOTHING) "is a stand-in" else "was exchanged since the yes to it"
        val where = if (row.standIn.real) ACCEPTED else Round.FILE
        return RoundFinding(Clears.OWNER, "$what $why. A yes to it in $where names the digest $digest")
    }

    /**
     * What the owner should know and what stands in nobody's way: which real ones he never said yes to. Nobody has to say
     * it to each of a hundred pictures, so they are named only for whoever has begun such a list.
     */
    fun told(title: RoundTitle): List<String> {
        val unseen = StandIns(story, title.met.standIns()).unseen
        return when {
            unseen.isEmpty() -> emptyList()
            story.accepted == null -> listOf("${unseen.size} real files have no yes in $ACCEPTED. $UNNOTICED")
            else -> unseen.map { "${place(it.episode)}: ${it.kind} ${it.asset} has no yes. Its digest is ${it.digest}" }
        }
    }

    private fun place(episode: Int) = if (episode == TITLE) "The title itself" else "Episode $episode"

    private fun language(
        language: PanelLanguage,
        title: RoundTitle,
    ): RoundFinding? {
        if (language == title.language) return null
        val name = language.name.lowercase()
        val table =
            things.languages.find { it.language == language }
                ?: return RoundFinding(Clears.US, "$name: not run, there is no table of its lines")
        val done = RoundLanguage.of(table, story)
        if (done.whole) return null
        val first =
            done.gaps
                .firstOrNull()
                ?.let { ". The first: ${it.line.origin.ifBlank { it.line.key }} ${it.rule.says}" }
                .orEmpty()
        return RoundFinding(Clears.TRANSLATOR, "$name is not whole: gaps ${done.gaps.size}, lines ${done.lines}$first")
    }

    /** By the number of a door and never by a name, because this list is sent around. */
    private fun doors(): RoundAnswer {
        val guests =
            things.book?.guests
                ?: return RoundAnswer.NotRun(
                    RoundPart.DOORS,
                    Clears.OWNER,
                    "there is no panel book. `studioc panel invite` begins one",
                )
        val others =
            guests.filter { it.language !in round.people.languages }.map {
                "door ${it.door.number} reads ${it.language.name.lowercase()}, which is not in this round"
            }
        val all = listOfNotNull(number(guests.size)) + others
        return RoundAnswer.Ran(RoundPart.DOORS, all.map { RoundFinding(Clears.OWNER, it) })
    }

    private fun number(invited: Int): String? =
        with(round.people) {
            when {
                invited == NOBODY -> "nobody is invited, and a build without doors opens for everybody"
                invited > most -> "$invited are invited, and the round is for $most"
                invited < finishFirst -> "$invited are invited, and $finishFirst should finish the first episode"
                else -> null
            }
        }

    private fun days(): List<RoundFinding> =
        if (round.days.last < today) {
            listOf(RoundFinding(Clears.OWNER, "the last day was ${round.days.last}"))
        } else {
            emptyList()
        }

    private companion object {
        const val TITLE = 0
        const val NOBODY = 0
        const val ACCEPTED = "${Round.FILE} under \"accepted\""
        const val UNNOTICED = "If one was exchanged, nobody would be asked. An empty list there has them all named"
    }
}

/** What stands in the way, one line each. "Not run" stands there like a finding, because it is not "fine". */
internal fun RoundAnswer.lines(): List<String> =
    when (this) {
        is RoundAnswer.Ran -> findings.map { "${part.says} · ${it.clears.says} · ${it.says}" }
        is RoundAnswer.NotRun -> listOf("${part.says} · ${clears.says} · not run: $why")
    }

/** What is only told. The cut could not decide the notes, and nobody could ever clear them, so they block nothing. */
private fun RoundCheck.aside(title: RoundTitle): List<String> =
    title.released.notes.map { "${RoundPart.LATER.says} · ${Clears.WRITER.says} · only told: $it" } +
        told(title).map { "${RoundPart.PLACEHOLDERS.says} · ${Clears.OWNER.says} · only told: $it" }

/** `studioc round check <round folder> <title folder>`. Zero only when nothing is left. */
internal fun roundCommand(call: PanelCall): Int {
    val words = call.operands
    if (words.size != OPERANDS || words.first() != CHECK) {
        call.output.appendLine("Usage: studioc round $CHECK <round folder> <title folder> [$AFTER <earlier build>]")
        return USAGE
    }
    val folder = RoundFolder(call.privateFolder(words[FOLDER]))
    val story = folder.round.story
    val things = RoundThings(folder.robots, folder.book, earlier = call.earlier(story.title))
    val check = RoundCheck(folder.round, things, PanelDay(LocalDate.now().toEpochDay().toInt()))
    var title: RoundTitle? = null
    val answers = check.answers { RoundTitle.of(call.file(words.last()), story).also { title = it } }
    val lines = answers.flatMap(RoundAnswer::lines)
    call.output.appendLine("Round ${folder.round.round} of ${story.title}, through episode ${story.through}")
    (lines + title?.let(check::aside).orEmpty()).forEach(call.output::appendLine)
    val looked = RoundPart.entries.joinToString { it.says }
    val end = if (lines.isEmpty()) "Nothing stands in the way. Looked at: $looked" else "In the way: ${lines.size}"
    call.output.appendLine(end)
    return if (lines.isEmpty()) SUCCESS else CONTENT_ERROR
}

private fun PanelCall.earlier(title: String): TitleFolder? {
    val earlier = options(AFTER)[AFTER]?.let { TitleFolder.read(file(it)) }
    if (earlier != null && earlier.pack.manifest.id.value != title) refuse("$AFTER is a build of another title")
    return earlier
}

private const val CHECK = "check"
private const val AFTER = "--after"
private const val OPERANDS = 3
private const val FOLDER = 1

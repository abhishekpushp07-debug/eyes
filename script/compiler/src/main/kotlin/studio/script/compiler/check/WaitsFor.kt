package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.hasOrders
import studio.script.compiler.lower.Written
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.EpisodeNeeds
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.compiler.report.PlacedNeed
import studio.script.compiler.report.how
import studio.script.compiler.report.pointsNowhere
import studio.script.compiler.report.title
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.nearestKey
import studio.script.model.story.CaseTable
import studio.script.model.story.NeedBook
import studio.script.model.story.NeedBook.Met

/**
 * The one rule of open needs. Open is a thing whose phase is still to come, and a beat whose phase is here while nothing
 * says how it plays. Both play as plain text, so tonight they cost the writer nothing: a draft names each thing once, and
 * not even that when `book/needs.toml` knows of it. A release stops at every one, unless a row says why it stays text. In
 * [KnownFindings] stand the few it names and passes.
 */
internal class WaitsFor(
    private val source: TitleSource,
    private val seasons: List<CheckedSeason>,
) {
    /** One thing the story asks for, and the rows that speak of it. A row for its line comes before one for the whole story. */
    private class Asked(
        val placed: PlacedNeed,
        val rows: List<Int>,
        val open: Boolean,
        /** It asks for a tool, a block of the binding file speaks of the question, and no answer in it has a target. */
        val begun: Boolean,
    )

    private val known = KnownFindings(source)
    private val book: Written<NeedBook>? =
        seasons.map { it.books.of(NeedBook.TABLE) }.takeIf { null !in it }?.firstOrNull()
    private val rows = book?.value?.need.orEmpty()

    /** While something cannot be read, a row would look as if it spoke of nothing, and that has a line to mend already. */
    private val whole =
        (book != null || NeedBook.TABLE.name !in source.book) &&
            seasons.all { season ->
                season.episodes.size == season.tree.episodes.size &&
                    season.tree.problems.none { it.severity == Severity.ERROR }
            }

    private val asked by lazy { if (whole) seasons.flatMap(::asked) else emptyList() }
    private val open by lazy { asked.filter { it.open && it.row()?.met != Met.TEXT } }

    /** Nobody has decided anything about these yet. */
    private val undecided by lazy { open.filter { it.rows.isEmpty() && it.problem(". ", it.forGood()) !in known } }

    /** What the phone can do and nothing says how, at every place. A draft names each kind of thing only once. */
    fun unbound(): List<Need> = undecided.map { it.placed.need }.filter { it.state == NeedState.Ready }

    fun problems(release: Boolean): List<Problem> {
        if (!whole) return emptyList()
        val wrong =
            rows.indices.mapNotNull { row ->
                val text = fault(row, asked) ?: rows[row].unsigned() ?: return@mapNotNull null
                val held = release && rows[row].unsigned() != null
                val severity = if (held) Severity.ERROR else Severity.WARNING
                Problem(ProblemCode.STORY_NEED_OPEN, severity, text, line(row))
            }
        if (release) return wrong + open.map { known.held(it.problem(". ", it.forGood())) }
        return wrong + once(undecided)
    }

    /** One line for a kind of thing, however often the story asks for it. */
    private fun once(open: List<Asked>): List<Problem> =
        open.groupBy { it.placed.need.title }.values.map { places ->
            val more = places.size.dec()
            val here =
                when (more) {
                    NONE -> ""
                    ONE -> ", at 1 more place too"
                    else -> ", at $more more places too"
                }
            val first = places.first()
            first.problem("$here. Only a release waits for it. ", first.quiet())
        }

    /** What quiets it tonight. A binding that is written already speaks for itself, once its phase is here. */
    private fun Asked.quiet(): String {
        val met = if (placed.place.binding == null) "later" else "binding"
        return if (placed.need.state == NeedState.Ready) "" else "Quiet until then: met = \"$met\" in book/needs.toml"
    }

    /** What lets a release go. No row can speak against a binding, so one that comes too early is taken out first. */
    private fun Asked.forGood() = if (placed.place.binding == null) FOR_GOOD else TOO_EARLY

    private fun asked(season: CheckedSeason): List<Asked> {
        val lists = season.lists()
        return season.tree.episodes.flatMap { episode ->
            val placed = EpisodeNeeds(source, season.tree, episode).placed()
            // Such a note says of the question below it that it is more than a list. So the note alone is named.
            val told = placed.filter { it.asksHow() && !it.need.bound }.map { it.place.item }
            val left = lists - told.toSet()
            placed.map { one ->
                val at = listOfNotNull(one.place.item, episode.under(one.place.item))
                val (every, here) = rows.indices.filter { rows[it].speaksOf(one) }.partition { rows[it].at == null }
                val asks = one.need.kind == NeedKind.PROMPT || one.asksHow()
                val begun = asks && episode.bindings.overrides.pointsNowhere(one.place.item)
                Asked(one, here.filter { season.lineOf(rows[it]) in at }.ifEmpty { every }, one.need.open(left), begun)
            }
        }
    }

    /** The questions for a tool with nothing to point at. They are asked as a list. Of an action speaks [ActionCheck]. */
    private fun CheckedSeason.lists(): Set<SourceRef> =
        episodes.flatMapTo(mutableSetOf()) { episode ->
            episode.pack.ops.indices
                .filter { pc ->
                    val ask = (episode.pack.ops[pc] as? Op.Ask)?.let { episode.pack.interactions[it.interaction] }
                    ask?.present == Presentation.TOOL && ask.tool !in OWN_PAGE && !ask.hasOrders()
                }.map { episode.sources.refs[it] }
        }

    private fun PlacedNeed.asksHow() = need.name.startsWith(HOW) || need.name == ANSWER

    /** No `at` can name a change of place, so the first line under it stands for it. */
    private fun SeasonEpisode.under(ref: SourceRef): SourceRef? =
        ast
            ?.items
            .orEmpty()
            .filter { it is Item.Message || it is Item.Event || it is Item.Pin || it is Item.Choice }
            .firstOrNull { it.ref.file == ref.file && it.ref.line >= ref.line }
            ?.ref

    /** The line of the script a row speaks of. Null for a row of another season. */
    private fun CheckedSeason.lineOf(row: NeedBook.Row): SourceRef? {
        val at = row.at ?: return null
        val pack = episodes.find { it.pack.header.season == at.season && it.pack.header.episode == at.episode }
        return pack?.sources?.refs?.getOrNull(at.pc)
    }

    private fun NeedBook.Row.speaksOf(one: PlacedNeed): Boolean =
        if (what == null) at != null else what.orEmpty().plain() == one.need.title.plain()

    private fun Asked.row(): NeedBook.Row? = rows.firstOrNull()?.let(this@WaitsFor.rows::get)

    /** The first thing that is wrong with a row, with what to write instead. */
    private fun fault(
        row: Int,
        asked: List<Asked>,
    ): String? {
        val all = asked.filter { row in it.rows }
        // A row for its whole line is about what is open there. The rest of the line plays already, and that is well.
        val mine = if (rows[row].what == null) all.filter { it.open }.ifEmpty { all } else all
        val first = mine.minOfOrNull { it.rows.first() }
        return when {
            mine.isEmpty() -> {
                stray(row, asked)
            }

            first != row && mine.none { it.rows.first() == row } -> {
                "Line ${line(checkNotNull(first)).line} says already how this is met. Take one of the two out"
            }

            else -> {
                rows[row].met.fault(mine)
            }
        }
    }

    /** What a row says of the way it is met, held against what is bound and what plays. */
    private fun Met.fault(mine: List<Asked>): String? {
        val bound = mine.firstNotNullOfOrNull { it.placed.place.binding }
        val still = mine.none { it.open }
        val plays = PLAYS.takeIf { still && bound == null }
        return when {
            this == Met.BINDING -> mine.firstOrNull { it.mute }?.placed?.silent() ?: plays
            bound != null -> "${bound.told()} says already how it plays. Take that out, or write met = \"binding\""
            still -> PLAYS
            this == Met.LATER && mine.all { it.placed.need.state == NeedState.Ready } -> mine.first().placed.here()
            else -> null
        }
    }

    private val Asked.mute get() = placed.place.binding == null && (open || namesATool())

    private fun PlacedNeed.here() = "Its phase is here. ${need.bind()}, or $IF_TEXT"

    private fun PlacedNeed.silent(): String {
        val or = if (need.state == NeedState.Ready) IF_TEXT else "met = \"later\""
        return "Nothing says how it plays at ${place.item.told()}. ${need.bind()}, or $or"
    }

    /** The note asks for a tool, and its question names that tool and nothing to use it on. */
    private fun Asked.namesATool() = begun && placed.asksHow()

    /** What stays text for good is somebody's decision, and he says why. */
    private fun NeedBook.Row.unsigned(): String? =
        when {
            met != Met.TEXT -> null
            why.orEmpty().split(' ').count { it.isNotBlank() } < A_REASON -> NO_REASON
            by.isNullOrBlank() -> NO_NAME
            else -> null
        }

    /** A row that speaks of nothing: the word is wrong, or the place is. */
    private fun stray(
        row: Int,
        asked: List<Asked>,
    ): String {
        val known = asked.map { it.placed.need.title }.distinct()
        val what = rows[row].what?.plain() ?: return if (rows[row].at == null) NOTHING else ELSEWHERE
        if (known.any { it.plain() == what }) {
            val whole = rows[row].at == null
            return if (whole) "Every place has a row of its own. Take this one out" else ELSEWHERE
        }
        val near = nearestKey(what, known)?.let { "Did you mean \"$it\"?" }
        return "The story asks for nothing of this name. ${near ?: "Copy the first column of the page of needs"}"
    }

    /** What waits, for which phase and for whom, at its line. */
    private fun Asked.problem(
        here: String,
        end: String,
    ): Problem {
        val need = placed.need
        val who = row()?.by?.let { " ($it)" }.orEmpty()
        val (code, waits) =
            when (val state = need.state) {
                is NeedState.Planned -> ProblemCode.STORY_NEED_PLANNED to "Phase ${state.phase} brings this$who"
                NeedState.New -> ProblemCode.STORY_NEED_OPEN to "Nobody builds this yet$who"
                NeedState.Ready -> ProblemCode.STORY_NEED_OPEN to "Nothing says yet how this plays$who"
            }
        val bind =
            when {
                need.state != NeedState.Ready -> ""
                begun -> "Its binding names nothing to touch or find: give its answers targets. "
                else -> "${need.bind()}. "
            }
        val message = "$waits: ${need.title}. It plays as plain text$here$bind$end"
        return Problem(code, Severity.WARNING, message.trim(), need.ref)
    }

    private fun Need.bind() = "Write its binding" + how?.let { ": $it" }.orEmpty()

    private fun SourceRef.told() = "$file:$line"

    private fun line(row: Int): SourceRef = checkNotNull(book).at("need[$row]")

    private fun String.plain() = replace("`", "").trim().lowercase()

    private companion object {
        /** Their page is made of the options themselves, so nobody writes targets for them. */
        val OWN_PAGE = setOf("devices", CaseTable.ENVELOPE, "night", "objection", "plea")
        const val HOW = "how"
        const val PLAYS = "This plays by now, and nothing is missing. Take the row out"
        const val NONE = 0
        const val ONE = 1
        const val A_REASON = 3
        const val FOR_GOOD = "For good? Then met = \"text\", with why and by, in book/needs.toml"
        const val TOO_EARLY =
            "Its binding is there and plays from then on. To go out before, take it out and write met = \"text\", " +
                "with why and by, in book/needs.toml"
        const val IF_TEXT = "met = \"text\" with why and by if it stays plain text"
        const val NO_REASON = "Say in three words or more why this stays plain text: why = \"...\""
        const val NO_NAME =
            "Say who decided that this stays plain text, a part in the work or initials: by = \"writer\""
        const val ELSEWHERE = "That line does not ask for it. Name another line, or leave out at"
        const val NOTHING = "Say what this row is about: what = \"...\", a line of the script in at, or both"
    }
}

/**
 * Most things play from their words alone. A note asks for more than the words below it, but not every one: a draft or a
 * tick has no binding to wait for, so nothing is missing once its phase is here.
 */
internal fun Need.open(lists: Set<SourceRef>): Boolean =
    state != NeedState.Ready ||
        when (kind) {
            NeedKind.NOTE -> !bound && name !in ALONE
            NeedKind.FILM -> name == ANSWER && !bound
            NeedKind.PROMPT -> ref in lists
            else -> false
        }

private const val ANSWER = "answer"
private val ALONE = setOf("draft", "seen", "ticks")

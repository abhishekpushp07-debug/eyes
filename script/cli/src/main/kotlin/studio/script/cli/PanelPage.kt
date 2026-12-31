package studio.script.cli

import studio.panel.BrokenHow
import studio.panel.GroupCounts
import studio.panel.PanelBasis
import studio.panel.PanelBook
import studio.panel.PanelDay
import studio.panel.PanelFact
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.panel.PanelReport

/** What the page is made of. All of it lies in the private folder. */
internal class PanelPapers(
    val basis: PanelBasis,
    /** For each episode the script as it is written now, then the editions that players may still hold. */
    val sheets: List<ScriptSheet>,
    val replies: List<PanelReply>,
    val book: PanelBook,
    val today: PanelDay,
)

/**
 * The page the writer reads in the evening. The first sentence says where most were lost. Then come the ten worst lines,
 * the roads of those who agreed to show theirs, and the script itself, with its quiet stretches folded away.
 *
 * No name and no mark stands on it, because it goes to the writer. A road has the number of a door, and only
 * `studioc panel list` and `studioc panel trace` say whose door that is.
 */
internal class PanelPage(
    private val papers: PanelPapers,
) {
    private val lines = PageLines(papers.sheets)
    private val basis = papers.basis

    /** Every number comes from here. It can be older than a road, and never moves by what fewer than five have done. */
    private val report = basis.report
    private val doors = papers.book.guests.associate { it.door.mark to "player ${it.door.number}" }
    private val roads = report.roads.map { PageRoad(doors[it.mark.shown] ?: STRANGER, it.records, lines) }
    private val words = report.words.groupBy { lines.placed(it.at) }
    private val replies = papers.replies.groupBy { lines.placed(it.at) }
    private val troubled = report.lines.filterValues { it != null && it.troubled() }.keys
    private val marked = troubled + words.keys + replies.keys + roads.flatMap { road -> road.steps.map { it.at } }

    fun html(): String = PageStyle.page(head() + worst() + roads() + episodes() + unknown())

    private fun head(): String {
        val players = report.handed.size
        val worst = report.worst(ONE).firstOrNull()
        val lead =
            when {
                basis.handedIn.isEmpty() -> "No player's file has arrived yet. Put what they give you into this folder."

                players == NONE -> "Files have arrived, and nobody in them says yes to being counted."

                worst != null -> "Most were lost ${lines.where(worst)}: ${lost(worst)} who came that far."

                players < GroupCounts.SMALLEST -> "$players so far. Counts begin at five. Below it a number is a name."

                report.episodes.values.all {
                    it == null
                } -> "Nobody is counted yet. Five have to be through with the same episode."

                else -> "Nobody was lost at a line that can be counted. No count may give a single player away."
            }
        val panel = "${players.of("player")}, ${papers.today.spoken()}"
        val title = "<p class=soft>$panel</p><h1>Where the story lost them</h1>"
        return "<header>$title<p class=lead>${lead.safe()}</p>${ages()}${limits()}</header>"
    }

    /** Else he would think that a file brought nothing, or that everybody who came to a line is counted there. */
    private fun limits(): String {
        val whole =
            "An evening is counted when somebody is through with it: at its end, gone on, or quiet for two weeks. " +
                "It comes in with four others or more, because by itself it would be the evening of one of them. " +
                "What all of them answered alike about themselves is told only from ten on."
        val cut =
            "Somebody opened their road late or closed it again. A late road leaves out the evenings that were " +
                "counted before, and a closed one leaves the counts. Beside an earlier page anything else would " +
                "give the others away."
        val open = "Where fewer than five of the others came, only those are counted whose road stands here."
        val hasOthers = report.roads.size < report.handed.size
        val told =
            listOfNotNull(
                whole.takeIf { hasOthers },
                open.takeIf { hasOthers && report.roads.isNotEmpty() },
                cut.takeIf { basis.isRoadCut },
            )
        return told.joinToString("") { "<p class=soft>$it</p>" }
    }

    /**
     * What a player did after he handed in his file is not in it, and nobody is called lost for that. How many came on
     * which day is not said: beside a count that can be a name.
     */
    private fun ages(): String {
        val days = report.handed.ifEmpty { return "" }.filterNotNull()
        val told =
            listOfNotNull(days.minOrNull(), days.maxOrNull())
                .distinct()
                .joinToString(" to ", "Files handed in: ", ".") { it.spoken() }
                .takeIf { days.isNotEmpty() }
        val unknown = "Not every file says on which day it was handed in.".takeIf { days.size < report.handed.size }
        val old =
            "What they did since then is not known. `studioc panel list` says whose are old."
                .takeIf { unknown != null || papers.today.number - days.min().number >= PanelReport.SILENT_DAYS }
        return listOfNotNull(told, unknown, old).joinToString(" ", "<p class=soft>", "</p>")
    }

    private fun lost(at: PanelLine): String =
        report.lines[at]?.let { "${it.of(PanelFact.Loss.ANY)} of the ${it.players}" }.orEmpty()

    private fun worst(): String {
        val worst = report.worst(TEN).ifEmpty { return "" }
        val rows = worst.joinToString("") { "<li>${lines.link(it)}${bar(it)}</li>" }
        return "<section><h2>The lines that lost most</h2><ol class=worst>$rows</ol></section>"
    }

    /** The whole bar is everybody who came as far as the line, the filled part is who was lost there. */
    private fun bar(at: PanelLine): String {
        val here = report.lines[at]?.takeIf { it.of(PanelFact.Loss.ANY) > NONE } ?: return ""
        return "<p class=bar><i><b style=\"width:${here.share()}%\"></b></i><span>${lost(at)} lost here</span></p>"
    }

    private fun roads(): String =
        roads.joinToString("") { road ->
            val steps =
                road.steps.joinToString(
                    "",
                ) { "<li><p class=soft>${it.told.safe()}</p>${lines.link(it.at)}</li>" }
            "<section><h2>The road of ${road.who.safe()}</h2><ol class=road>$steps</ol></section>"
        }

    private fun episodes(): String {
        val seen = mutableSetOf<Pair<Int, Int>>()
        return papers.sheets.joinToString("") { sheet ->
            val newest = seen.add(sheet.at.season to sheet.at.episode)
            val here = marked.filter(sheet::holds)
            val summary = summary(sheet.at)
            // That nobody stumbled is worth a line too, else he would think that nobody was there.
            if (here.isEmpty() && summary.isEmpty()) return@joinToString ""
            val title = "<h2>${lines.title(sheet.at).safe()}</h2>"
            val note = if (newest) "" else "<p class=soft>As it was in an earlier build.</p>"
            val strip =
                PageStrip.of(
                    sheet,
                    here
                        .mapNotNull { at ->
                            report.lines[at]?.let { at to it.share() }
                        }.toMap(),
                )
            "<section>$title$note$summary$strip<ol class=script>${script(sheet, here)}</ol></section>"
        }
    }

    /** [at] is one edition of an episode. No number stands over two of them. */
    private fun summary(at: PanelLine): String {
        val all = report.episodes[at] ?: return ""
        val said =
            all.answers
                .filterIsInstance<PanelFact.Said>()
                .groupBy { it.question }
                .toSortedMap()
        val answers =
            said.map { (question, given) ->
                given.joinToString(prefix = "${PanelSentences.asked(question)} ") {
                    "${all.of(it)} ${PanelSentences.spoken(it.answer)}"
                }
            }
        val opened = "${all.players} opened it, ${all.of(PanelFact.Finished)} finished it"
        return (listOf(opened) + answers).joinToString("") { "<p class=soft>${it.safe()}</p>" }
    }

    /** A marked line stands among its neighbours, a question among its answers. What nobody stumbled over is one tap away. */
    private fun script(
        sheet: ScriptSheet,
        here: List<PanelLine>,
    ): String {
        val places = here.associateBy(sheet::row)
        val open =
            sheet.rows.indices
                .filter { sheet.rows[it] in places }
                .flatMap { it.dec()..sheet.end(it) }
                .toSet()
        return sheet.rows.indices.toList().runs { it in open }.joinToString("") { run ->
            val rows = run.map(sheet.rows::get)
            val told = rows.joinToString("") { row -> line(row, places[row]) }
            if (run.first() in
                open
            ) {
                told
            } else {
                "<li class=fold><details><summary>${rows.size.of(
                    "quiet line",
                )}</summary><ol>$told</ol></details></li>"
            }
        }
    }

    private fun line(
        row: ScriptRow,
        at: PanelLine?,
    ): String {
        val text = "<q>${row.text.safe()}</q>"
        return if (at ==
            null
        ) {
            "<li class=quiet>$text</li>"
        } else {
            "<li class=hit id=\"${lines.id(at)}\">$text<small>line ${row.number}</small>${beside(at)}</li>"
        }
    }

    private fun beside(at: PanelLine): String {
        val told = report.lines[at]?.let { lines.sentences(at).of(it) }.orEmpty()
        val seen =
            roads.flatMap { road ->
                road.steps.filter { it.at == at }.map { "${road.who.replaceFirstChar(Char::uppercase)}: ${it.told}" }
            }
        val notes = (told + seen).joinToString("") { "<li>${it.safe()}</li>" }
        val remarks = words[at].orEmpty().joinToString("") { "<blockquote><bdi>${it.text.safe()}</bdi></blockquote>" }
        return "${bar(at)}<ul>$notes</ul>$remarks${answer(at)}"
    }

    /** One box for each who is meant, and for each answer that stands there already: only what is in a box is saved. */
    private fun answer(at: PanelLine): String {
        val old = replies[at].orEmpty()
        val open = if (old.isEmpty()) "" else " open"
        val new = meant(at).filter { one -> old.none { it.broke == one.broke && it.wrote == one.wrote } }
        val boxes =
            (old + new).joinToString("") {
                val blank = PanelReply.write(listOf(it.copy(text = "")))
                "<label><small>${PanelSentences.meant(it).safe()}</small>" +
                    "<textarea data-reply=\"${blank.safe()}\">${it.text.safe()}</textarea></label>"
            }
        return "<details class=answer$open><summary>Answer in the next build</summary>$boxes</details>"
    }

    /** Whoever was lost, whoever wrote, and whoever had it break under him never read what is said to the others. */
    private fun meant(at: PanelLine): List<PanelReply> {
        val lost = PanelReply(at, lines.until(at), lines.clock(at), "")
        val wrote =
            words[at]
                .orEmpty()
                .map { it.day }
                .distinct()
                .sorted()
        val facts = report.lines[at]?.answers.orEmpty()
        val broke = BrokenHow.entries.filter { PanelFact.Broke(it) in facts }
        return listOf(lost) + wrote.map { lost.copy(wrote = it) } + broke.map { lost.copy(broke = it) }
    }

    /** Lines of a build whose script was never read here. A wrong line would be worse than none. */
    private fun unknown(): String {
        val rows = marked.filterNot(lines::known).ifEmpty { return "" }
        val told =
            rows.joinToString("") {
                "<li class=hit id=\"${lines.id(it)}\"><p>${lines.where(it).safe()}</p>${beside(it)}</li>"
            }
        val why = "The script has changed since, and this folder has not kept it as it was."
        return "<section><h2>From an unknown build</h2><p class=soft>$why</p><ol class=script>$told</ol></section>"
    }

    private fun GroupCounts<PanelFact>.troubled() =
        answers.any {
            it is PanelFact.Loss || it is PanelFact.Broke || it is PanelFact.Missed ||
                (it is PanelFact.Solved && it.hint > NONE)
        }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TEN = 10
        const val STRANGER = "somebody who is not in the book"
    }
}

private const val PERCENT = 100

/** How many of a hundred who came here were lost here. */
private fun GroupCounts<PanelFact>.share(): Int = of(PanelFact.Loss.ANY) * PERCENT / players

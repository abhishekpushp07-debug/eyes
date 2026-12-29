package studio.script.compiler.report

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine

private const val NONE = 0
private const val ONE = 1

/**
 * The map of a season as one file that opens anywhere without a network. The story runs downwards, a condition is a box
 * around what it opens, and a flag that is clicked lights up wherever it is set or asked for.
 *
 * Without [words] the page holds lines, flags and counts and no sentence of the story, so it can be passed on.
 */
public class BranchPage(
    private val episodes: List<LoweredEpisode>,
    private val words: Boolean = false,
    asked: Map<FlagId, List<SourceRef>> = emptyMap(),
    player: ContactId? = null,
) {
    private val map = BranchMap.of(episodes, asked, player)
    private val into = map.roads.filterNot { it.taken }.associateBy { it.at }
    private val past = map.roads.filter { it.taken }.associateBy { it.at }

    public fun html(title: String): String {
        val page = checkNotNull(javaClass.getResource("/studio/branches.html")).readText()
        val body =
            head(title) + look() + "<div>" + episodes.joinToString("") { EpisodeRiver(it).html() } + "</div>" + index()
        return page.replace("{{title}}", title.escaped()).replace("{{body}}", body)
    }

    private fun head(title: String): String {
        val dead = into.count { (at, road) -> !road.open && past.getValue(at).open }
        val asks = episodes.sumOf { episode -> episode.pack.ops.count { it is Op.Ask } }
        val counts = "${episodes.size.of("episode")}, ${asks.of("question")}, ${into.size.of("condition")}"
        val found = if (dead == NONE) "Every passage can be reached." else "${dead.of("passage")} can never be reached."
        return "<header><h1>${title.escaped()}</h1><p>$found <span class=dim>$counts.</span></p></header>"
    }

    /** What deserves a look, first. */
    private fun look(): String {
        val roads =
            into.values.mapNotNull { road ->
                road.state()?.let {
                    "<li><a href=\"#${road.id()}\">${road.place()}</a> $it: ${road.condition.html()}</li>"
                }
            }
        val flags =
            listOf(
                "Set and never asked for" to map.flags.filterValues { it.read.isEmpty() },
                "Asked for and never set" to map.flags.filterValues { it.set.isEmpty() },
            ).mapNotNull { (what, flags) ->
                flags.keys
                    .joinToString(" ") { it.html() }
                    .ifEmpty { null }
                    ?.let { "<li>$what: $it</li>" }
            }
        if (roads.isEmpty() && flags.isEmpty()) return ""
        return "<section class=look><strong>Worth a look</strong><ul>${(roads + flags).joinToString("")}</ul></section>"
    }

    private fun index(): String {
        val rows =
            map.flags.entries.sortedBy { it.key.value }.joinToString("") { (flag, use) ->
                "<li>${flag.html()} <small class=dim>set ${use.set.size}, asked ${use.read.size}</small></li>"
            }
        return "<nav aria-label=Flags><h2>Flags</h2><ul>$rows</ul></nav>"
    }

    private fun Road.id() = "e${at.episode}-${at.pc}"

    private fun Road.place() = "Episode ${at.episode}, line ${ref.line}"

    /** Null when both sides can be played, as they should. */
    private fun Road.state(): String? {
        val passed = past.getValue(at).open
        return when {
            open && passed -> null
            open -> "is always played"
            passed -> "can never be played"
            else -> "stands in a passage that is never reached"
        }
    }

    /** One episode from its first line to its last. */
    private inner class EpisodeRiver(
        private val episode: LoweredEpisode,
    ) {
        private val header = episode.pack.header
        private val out = StringBuilder()
        private val plain = mutableListOf<Int>()

        fun html(): String {
            val name = if (words) " · ${header.name.escaped()}" else ""
            out.append("<section><h2>Episode ${header.episode}$name</h2>")
            val closing = ArrayDeque<Int>()
            for ((pc, op) in episode.pack.ops.withIndex()) {
                while (closing.lastOrNull() == pc) {
                    run()
                    out.append("</div></details>")
                    closing.removeLast()
                }
                step(pc, op)
                if (op is Op.JumpUnless) closing.add(op.to)
            }
            run()
            closing.forEach { _ -> out.append("</div></details>") }
            return out.append("</section>").toString()
        }

        private fun step(
            pc: Int,
            op: Op,
        ) {
            if (op !is Op.JumpUnless && op !is Op.Ask && (op as? Op.Lock)?.endsEpisode != true) {
                if (op !is Op.Enter && op !is Op.Jump) plain.add(pc)
                return
            }
            run()
            when (op) {
                is Op.JumpUnless -> {
                    fork(
                        into.getValue(StoryLine(header.season, header.episode, pc)),
                    )
                }

                is Op.Ask -> {
                    ask(line(pc), episode.pack.interactions[op.interaction])
                }

                else -> {
                    out.append("<p class=end>The episode can end here <small>line ${line(pc)}</small></p>")
                }
            }
        }

        private fun line(pc: Int) = episode.sources.refs[pc].line

        private fun fork(road: Road) {
            val state = road.state()
            val look =
                if (state == null) {
                    ""
                } else if (road.open) {
                    " always"
                } else {
                    " closed"
                }
            val mark = state?.let { " <span class=mark>$it</span>" }.orEmpty()
            out
                .append("<details open class=\"fork$look\" id=\"${road.id()}\"><summary>${road.condition.html()} ")
                .append("<small class=dim>line ${road.ref.line}</small>$mark</summary><div>")
        }

        private fun ask(
            line: Int,
            question: InteractionDef,
        ) {
            val prompt = if (words) question.prompt.escaped() else "Question"
            out.append("<div class=ask>$prompt <small class=dim>line $line</small><ul>")
            for ((index, option) in question.options.withIndex()) {
                val label = if (words) option.label.escaped() else "Answer ${index.inc()}"
                val flags = option.flags.joinToString(" ") { it.html() }
                val wrong = if (option.result == ChoiceResult.WRONG) " <small class=dim>wrong</small>" else ""
                out.append("<li>$label$wrong $flags</li>")
            }
            out.append("</ul></div>")
        }

        /** What plays between two forks, as one step. */
        private fun run() {
            if (plain.isEmpty()) return
            val lines = plain.map(::line)
            val pins = plain.mapNotNull { (episode.pack.ops[it] as? Op.Grant)?.pin?.value }
            val said = plain.firstNotNullOfOrNull { ((episode.pack.ops[it] as? Op.Say)?.body as? Body.Text)?.text }
            val first = if (words && said != null) "“${said.escaped()}” " else ""
            val found = if (pins.isEmpty()) "" else ", finds ${pins.joinToString()}"
            val place =
                if (lines.min() ==
                    lines.max()
                ) {
                    "line ${lines.min()}"
                } else {
                    "lines ${lines.min()} to ${lines.max()}"
                }
            out
                .append("<p class=run>$first<span class=dim>${plain.size.of("step")}$found · ")
                .append("$place</span></p>")
            plain.clear()
        }
    }
}

private fun FlagId.html() =
    "<button type=button aria-pressed=false data-flag=\"${value.escaped()}\">${value.escaped()}</button>"

private fun FlagExpr.html() =
    terms.withIndex().joinToString(" ") { (index, term) ->
        (if (index == NONE) "if " else "and ") + (if (term.negated) "not " else "") + term.flag.html()
    }

private fun Int.of(name: String) = "$this $name${if (this == ONE) "" else "s"}"

private fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

package studio.script.compiler.report

import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path

/** What a season asks of the phone, beat by beat, from its script, its notes and its bindings. */
public object NeedsTable {
    public fun of(
        source: TitleSource,
        tree: SeasonTree,
    ): List<Need> = tree.episodes.flatMap { EpisodeNeeds(source, tree, it).find() }

    /** For the writer: what nobody has built comes first, then what waits, then what plays. */
    public fun markdown(needs: List<Need>): String =
        buildString {
            val (new, known) = needs.partition { it.state == NeedState.New }
            val (planned, ready) = known.partition { it.state is NeedState.Planned }
            appendLine("# What the story asks for")
            section("Nobody knows these yet", new)
            section("These wait for their phase and play as plain text until then", planned)
            section("These play", ready)
        }

    public fun write(
        source: TitleSource,
        seasons: List<SeasonTree>,
        directory: Path,
    ): List<Need> {
        val needs = seasons.flatMap { of(source, it) }
        Files.createDirectories(directory)
        Files.writeString(directory.resolve("needs.md"), markdown(needs))
        return needs
    }

    private fun StringBuilder.section(
        title: String,
        needs: List<Need>,
    ) {
        if (needs.isEmpty()) return
        appendLine().appendLine("## $title").appendLine()
        appendLine("| What | Phase | Times | Bound | Where |").appendLine("|---|---|---|---|---|")
        val sorted = needs.sortedWith(compareBy({ it.kind }, { it.name }))
        for ((ability, rows) in sorted.groupBy { it.kind to it.name }) {
            val (kind, name) = ability
            val phase = (rows.first().state as? NeedState.Planned)?.phase ?: ""
            val words = Abilities.words(kind, name) ?: "${kind.name.lowercase()} `$name`"
            appendLine("| $words | $phase | ${rows.size} | ${rows.count { it.bound }} | ${places(rows)} |")
        }
    }

    private fun places(needs: List<Need>): String =
        needs.groupBy { it.ref.file }.entries.joinToString("; ") { (file, rows) ->
            file.substringAfterLast('/') + ": " + rows.map { it.ref.line }.distinct().joinToString(", ")
        }
}

/** What it is in a few plain words, for a page. Null for what nobody knows. */
public val Need.words: String? get() = Abilities.words(kind, name)

/** The first column of the page, as it is copied into `book/needs.toml`. */
internal val Need.title: String get() = words ?: "${kind.name.lowercase()} $name"

/**
 * `abilities.tsv` says for every kind whether it plays, and for every form of answer in which way of asking a hand can give
 * it (decision 138). The phase that builds a thing changes its row to `ready`.
 */
internal object Abilities {
    private const val FILE = "/abilities.tsv"
    private const val READY = "ready"
    private const val SEARCH = 4
    private const val INSTEAD = 6
    private const val TAKES = 4
    private const val SILENCE = "nothing"
    private const val PHOTO = "(photo)"
    private const val CHAT = "(chat photo)"

    /** Whether a file is a photo whose panel he can open, and where. An answer can have a row of its own for each. */
    enum class Panel(
        internal val rows: List<String>,
        internal val said: String,
    ) {
        /** A paper, or whatever else has none. */
        NONE(listOf(""), ""),
        GALLERY(listOf(PHOTO, ""), " of a photo"),

        /** A message shows it, and this phone has no gallery. */
        CHAT_ONLY(listOf(CHAT, PHOTO, ""), " of a photo that only a chat shows"),
    }

    /** What one way of asking has: `ready`, `waits` or `no`, and with it the test, or the pocket or phase that brings the hand. */
    class Hand(
        val word: String,
        val proof: String,
    ) {
        val ready: Boolean get() = word == READY
    }

    @Suppress("LongParameterList") // One for each column.
    class Row(
        val kind: NeedKind,
        val name: String,
        val state: NeedState,
        val words: String,
        /** Of an answer: a word for each way of asking. */
        val hands: Map<Asking, Hand>,
        /** Of an answer: what a writer does where no hand gives it. */
        val instead: String?,
        /** Of a tool: the only answers that it takes. Empty where nobody has said so. */
        val takes: List<String>,
    ) {
        /** Of an answer, as a writer reads it. */
        val form: String
            get() = name.substringBefore('(') + "(..)" + Panel.entries.last { name.endsWith(it.rows.first()) }.said
    }

    val rows: List<Row> by lazy {
        val file = checkNotNull(Abilities::class.java.getResourceAsStream(FILE)) { "The list of abilities is missing" }
        file.bufferedReader().useLines { lines -> lines.filterNot { it.startsWith("#") }.map(::row).toList() }
    }

    private val table by lazy { rows.associateBy { it.kind to it.name } }

    fun state(
        kind: NeedKind,
        name: String,
    ): NeedState = table[kind to name]?.state ?: NeedState.New

    fun words(
        kind: NeedKind,
        name: String,
    ): String? = table[kind to name]?.words

    /** The row of a form of answer, first its own for a photo. Null for what is none, as `grounds(..)` around the papers of a case. */
    fun answer(
        name: String,
        panel: Panel = Panel.NONE,
    ): Row? = panel.rows.firstNotNullOfOrNull { table[NeedKind.ANSWER to name + it] }

    /** All that this [tool] takes, or nothing when nobody has said so. */
    fun takes(tool: String?): List<String> = tool?.let { table[NeedKind.PROMPT to it] }?.takes.orEmpty()

    /**
     * Whether the page of this [tool] takes [answer]. What is no answer of a writer it need not know, and silence has a button
     * beside every tool.
     */
    fun takes(
        tool: String?,
        answer: String,
    ): Boolean = takes(tool).let { it.isEmpty() || answer in it } || answer == SILENCE || answer(answer) == null

    private fun row(line: String): Row {
        val cells = line.split('\t')
        val (kind, name, state, words) = cells
        val ways = if (kind == NeedKind.ANSWER.name) listOf(state) + cells.subList(SEARCH, INSTEAD) else emptyList()
        val hands = ways.map { Hand(it.substringBefore(' '), it.substringAfter(' ', "")) }
        val takes = if (kind == NeedKind.PROMPT.name) cells.getOrNull(TAKES)?.split(' ').orEmpty() else emptyList()
        val phase = state.toIntOrNull()?.let(NeedState::Planned)
        val plays = if (state.startsWith(READY)) NeedState.Ready else phase ?: NeedState.New
        return Row(
            NeedKind.valueOf(kind),
            name,
            plays,
            words,
            Asking.entries.zip(hands).toMap(),
            cells.getOrNull(INSTEAD),
            takes,
        )
    }
}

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

/** What the writer types in the binding file so that it plays. Null for what plays from its words alone. */
internal val Need.how: String? get() = Abilities.row(kind, name)?.how

/** The phone can do it, only a binding can say how, and none does. So it plays as plain text. */
public val Need.unsaid: Boolean get() = state == NeedState.Ready && !bound && how != null

/** `abilities.tsv` says for every kind whether it plays. The phase that builds a thing changes its row to `ready`. */
internal object Abilities {
    private const val FILE = "/abilities.tsv"
    private const val READY = "ready"
    private const val HOW = 4

    class Row(
        val kind: NeedKind,
        val name: String,
        val state: NeedState,
        val words: String,
        val how: String?,
    )

    val rows: List<Row> by lazy {
        val file = checkNotNull(Abilities::class.java.getResourceAsStream(FILE)) { "The list of abilities is missing" }
        file.bufferedReader().useLines { lines -> lines.filterNot { it.startsWith("#") }.map(::row).toList() }
    }

    private val table by lazy { rows.associateBy { it.kind to it.name } }

    fun row(
        kind: NeedKind,
        name: String,
    ): Row? = table[kind to name]

    fun state(
        kind: NeedKind,
        name: String,
    ): NeedState = row(kind, name)?.state ?: NeedState.New

    fun words(
        kind: NeedKind,
        name: String,
    ): String? = row(kind, name)?.words

    private fun row(line: String): Row {
        val cells = line.split('\t')
        val (kind, name, state, words) = cells
        val plays = if (state == READY) NeedState.Ready else NeedState.Planned(state.toInt())
        return Row(NeedKind.valueOf(kind), name, plays, words, cells.getOrNull(HOW))
    }
}

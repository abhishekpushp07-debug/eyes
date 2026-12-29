package studio.script.compiler.report

import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.withCalls
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.ResolveMode
import studio.script.compiler.sem.SayMode
import java.nio.file.Files
import java.nio.file.Path

public object ReviewSheet {
    public fun write(
        source: TitleSource,
        tree: SeasonTree,
        directory: Path,
        overridden: Set<SourceRef> = emptySet(),
    ) {
        val episodes = tree.episodes.mapNotNull { it.ast }
        val beats = Beats(source.manifest, source.cast.withCalls(tree), episodes = episodes)
        val rows = ReviewRows(source, beats, overridden)
        for (episode in episodes) rows.collect(episode, tree.resolved.contexts)
        Files.createDirectories(directory)
        Files.writeString(directory.resolve("review.csv"), rows.choices.toString())
        Files.writeString(directory.resolve("beats-review.csv"), rows.foreign.toString())
    }
}

private class ReviewRows(
    private val source: TitleSource,
    private val beats: Beats,
    private val overridden: Set<SourceRef>,
) {
    val choices = StringBuilder("episode,line,context,present,resolve,say,prompt,overridden\n")
    val foreign = StringBuilder("episode,line,option_line,segment,context,prompt,overridden\n")

    fun collect(
        episode: EpisodeAst,
        contexts: Map<SourceRef, Context>,
    ) {
        val locations = ChoiceContext.resolve(episode, contexts)
        for (choice in episode.items.filterIsInstance<Item.Choice>()) {
            record(episode.number.toString(), choice, locations.getValue(choice.ref))
        }
    }

    private fun record(
        episode: String,
        choice: Item.Choice,
        context: Context,
    ) {
        val title = source.manifest
        val prompt = words.findAll(choice.prompt).take(PREVIEW).joinToString(" ") { it.value }
        val line = choice.ref.line.toString()
        val location =
            when (context) {
                is Context.InThread -> "thread/${context.id}"
                is Context.InApp -> "app/${context.id}"
                Context.InScene -> "scene"
            }
        val present = Present.infer(choice, context, title.vocab)
        val resolve = ResolveMode.infer(choice, present, title.meters)
        val changed = choice.ref in overridden || choice.options.any { it.ref in overridden }
        val modes =
            choice.options.joinToString("/") {
                when (SayMode.infer(it.label, present, context, title.vocab)) {
                    is SayMode.Quoted -> "quoted"
                    SayMode.None -> "none"
                    SayMode.Label -> "label"
                }
            }
        choices.row(
            episode,
            line,
            location,
            display(present),
            resolve.name.lowercase(),
            modes,
            prompt,
            changed.toString(),
        )
        reviewForeign(episode, choice, context, location, prompt)
    }

    private fun reviewForeign(
        episode: String,
        choice: Item.Choice,
        context: Context,
        location: String,
        prompt: String,
    ) {
        val line = choice.ref.line.toString()
        for (option in choice.options) {
            beats.split(option.outcome, context).forEachIndexed { index, beat ->
                if (beat.kind == "narration.foreign") {
                    val edited = choice.ref in overridden || option.ref in overridden
                    foreign.row(
                        episode,
                        line,
                        option.ref.line.toString(),
                        index.inc().toString(),
                        location,
                        prompt,
                        edited.toString(),
                    )
                }
            }
        }
    }

    private fun display(value: Present): String =
        when (value) {
            Present.Card -> "card"
            Present.Reply -> "reply"
            Present.Proof -> "proof"
            is Present.Tool -> "tool/${value.kind}"
        }

    private fun StringBuilder.row(vararg cells: String) {
        appendLine(
            cells.joinToString(",") { cell ->
                val safe = if (cell.firstOrNull() in operators) "'$cell" else cell
                val short = safe.take(LIMIT).dropLastWhile { it.isHighSurrogate() }
                "\"" + short.replace("\"", "\"\"") + "\""
            },
        )
    }

    private companion object {
        val words = Regex("""\S+""")
        val operators = setOf('=', '+', '-', '@')
        const val PREVIEW = 6
        const val LIMIT = 60
    }
}

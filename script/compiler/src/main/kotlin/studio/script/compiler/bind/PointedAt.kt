package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Target

/** A point of a picture, in parts of its width and height from 0 to 1. */
public data class Corner(
    val x: Double,
    val y: Double,
)

/** What a hand can point at. */
public sealed interface Pointed {
    /**
     * Two opposite corners of a rectangle or every corner of an outline. A second place with the same [name] moves the first.
     * Without corners it is the place that already has this name, where it stands.
     */
    public data class Place(
        val picture: AssetId,
        val corners: List<Corner>,
        val name: String,
    ) : Pointed

    /** A line of a paper or a row of a log, counted from one, or only these [words] of it. */
    public data class Paper(
        val file: AssetId,
        val line: Int,
        val words: String? = null,
    ) : Pointed

    /** One frame of a clip, or everything from a frame to another. */
    public data class Film(
        val clip: AssetId,
        val from: Int,
        val to: Int = from,
    ) : Pointed

    /** A message or a clue in the script, or only these [words] of the message. */
    public data class Line(
        val ref: SourceRef,
        val words: String? = null,
    ) : Pointed
}

/** Turns what a hand pointed at into the words a person would type, for one episode. It may be kept while the file changes. */
public class PointedAt(
    source: TitleSource,
    private val tree: SeasonTree,
    private val episode: Int,
) {
    private val anchors =
        Anchors(tree, tree.episodes.single { it.number == episode }, source.fileDeclarations().getOrNull())
    private val short = ShortWords(anchors)
    private val cuts = PictureCuts(source.titleDir)

    /** The shortest words that find this line of the script again, as `at` and `until` take them. */
    public fun words(line: SourceRef): Outcome<String> {
        val item = anchors.items.find { it.ref == line }
        val found = item?.let(short::of) ?: question(line)?.let { (question, index) -> short.option(question, index) }
        return found?.let { Outcome.Ok(it) } ?: refused(line, "No words lead to this line and to no other")
    }

    /**
     * What changes in [text], the binding file, to make [pointed] the answer of [option], the line of an option in the script.
     * It takes the place of what the option had, or stands [beside] it as one more thing that counts.
     */
    public fun answer(
        text: String,
        option: SourceRef,
        pointed: Pointed,
        beside: Boolean = false,
    ): Outcome<Stroke> {
        val (question, index) = question(option) ?: return refused(option, "This line of the script is no answer")
        val drawn =
            if (pointed is Pointed.Place &&
                pointed.corners.isNotEmpty()
            ) {
                draw(text, pointed, option)
            } else {
                Outcome.Ok(text)
            }
        return drawn.flatMap { ready ->
            read(ready)
                .flatMap { file -> AnswerRow(anchors, short, file, question, index).edit(option, pointed, beside) }
                .flatMap { BindingWriter.put(ready, it) }
                .map { Stroke.between(text, it) }
        }
    }

    /** What [option] takes for its answer in [text], as a person typed it. */
    public fun said(
        text: String,
        option: SourceRef,
    ): List<String> {
        val (question, index) = question(option) ?: return emptyList()
        val file = read(text).getOrNull() ?: return emptyList()
        return AnswerRow(anchors, short, file, question, index).said
    }

    /** The pictures and papers of [text] that a hand can point at. */
    public fun shelf(text: String): Outcome<Shelf> =
        read(text).map { Shelf.of(TargetScope(anchors, it, anchors.tree.apps)) }

    /** What changes in [text] when somebody looked at the new [picture] and every place on it still fits. */
    public fun stillFits(
        text: String,
        picture: AssetId,
    ): Outcome<Stroke> =
        read(text).flatMap { file ->
            DrawnPlace
                .fits(file, picture, cuts)
                .fold<BindingEdit, Outcome<String>>(Outcome.Ok(text)) { ready, edit ->
                    ready.flatMap { BindingWriter.put(it, edit) }
                }.map { Stroke.between(text, it) }
        }

    private fun draw(
        text: String,
        place: Pointed.Place,
        ref: SourceRef,
    ) = read(text).flatMap { DrawnPlace.edit(it, place, ref, cuts) }.flatMap { BindingWriter.put(text, it) }

    private fun read(text: String) = BindingFile.parse("e$episode.bind.toml", text)

    private fun question(option: SourceRef): Pair<Item.Choice, Int>? =
        anchors.items.filterIsInstance<Item.Choice>().firstNotNullOfOrNull { choice ->
            choice.options
                .indexOfFirst { it.ref == option }
                .takeIf { it in choice.options.indices }
                ?.let { choice to it }
        }
}

internal fun refused(
    ref: SourceRef,
    message: String,
): Outcome.Err = Outcome.Err(listOf(invalid(ref, message)))

/** The row of one option in the binding file, found or new. */
private class AnswerRow(
    private val anchors: Anchors,
    private val short: ShortWords,
    private val file: BindingFile,
    private val question: Item.Choice,
    private val index: Int,
) {
    private val scope = TargetScope(anchors, file, anchors.tree.apps)
    private val choices = file.blocks("choice")
    private val row = choices.indexOfFirst { anchors.choice(it).getOrNull() == question }
    private val options = choices.getOrNull(row)?.children("option").orEmpty()
    private val at = options.indexOfFirst { chosen(it) == index }

    val said: List<String> get() = options.getOrNull(at)?.strings("targets").orEmpty()

    fun edit(
        ref: SourceRef,
        pointed: Pointed,
        beside: Boolean,
    ): Outcome<BindingEdit> =
        PointedWords(scope, short, ref).of(pointed, others()).flatMap { words ->
            val target = scope.target(words, ref) ?: return@flatMap refused(ref, scope.advice(words))
            val kept = said.filter { beside || scope.target(it, ref) == target }
            val new = if (kept.any { scope.target(it, ref) == target }) kept else kept + words
            val cells = mapOf("targets" to JsonArray(new.map(::JsonPrimitive)))
            if (at in options.indices) Outcome.Ok(BindingEdit("choice[$row].option[$at]", cells)) else fresh(cells, ref)
        }

    private fun fresh(
        cells: Map<String, JsonElement>,
        ref: SourceRef,
    ): Outcome<BindingEdit> {
        val start = short.option(question, index) ?: return refused(ref, "Two answers of this question begin alike")
        val option = mapOf("at" to JsonPrimitive(start)) + cells
        if (row in choices.indices) return Outcome.Ok(BindingEdit("choice[$row].option[${options.size}]", option))
        val at = question() ?: return refused(ref, "No words lead to this question and to no other")
        return Outcome.Ok(
            BindingEdit(
                "choice[${choices.size}]",
                at + ("option" to JsonArray(listOf(JsonObject(option)))),
            ),
        )
    }

    /** Questions that read alike are told apart by their number. */
    private fun question(): Map<String, JsonElement>? {
        short.of(question)?.let { return mapOf("at" to JsonPrimitive(it)) }
        val alike = anchors.items.count { it is Item.Choice && it.prompt == question.prompt }
        return (FIRST..alike)
            .map { mapOf("at" to JsonPrimitive(question.prompt), "nth" to JsonPrimitive(it)) }
            .find { anchors.choice(BindingBlock(JsonObject(it), question.ref)).getOrNull() == question }
    }

    private fun chosen(option: BindingBlock): Int? {
        val start = option["at"].orEmpty()
        return question.options.indices.singleOrNull { question.options[it].label.startsWith(start) }
    }

    /** What the other options of this question already take. */
    private fun others(): List<Target> =
        options
            .filter { chosen(it) != index }
            .flatMap { it.strings("targets") }
            .mapNotNull { scope.target(it, question.ref) }

    private companion object {
        const val FIRST = 1
    }
}

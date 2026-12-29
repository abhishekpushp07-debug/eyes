package studio.script.compiler.bind

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.validate
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.pack.StructureHash
import java.nio.file.Files
import java.nio.file.Path

private const val FILE = "book/second-look.toml"
private const val TABLE = "look"
private const val MARK = 12
private val answers = ListSerializer(ListSerializer(Target.serializer()))
private val name = Regex("""e(?<episode>\d+)\.(q(?<question>\d+)|b\d+)""")

internal enum class Said { OPEN, YES, NO, LATER }

/**
 * One beat the writer was asked about. The tool writes [story] and [earlier] when it asks: which story it had read, and
 * what each option was answered with at that time. The writer adds [said] and [why].
 */
internal data class SecondWord(
    val item: String,
    val story: String,
    val earlier: List<List<Target>>,
    val said: Said = Said.OPEN,
    val why: String = "",
) {
    private val episode: Int? = part("episode")
    val question: Int? = part("question")?.dec()

    fun isAbout(pack: EpisodePack): Boolean = episode == pack.header.episode

    private fun part(of: String): Int? =
        name
            .matchEntire(item)
            ?.groups
            ?.get(of)
            ?.value
            ?.toIntOrNull()

    fun toToml(): String =
        listOf(
            "item" to item,
            "answer" to "",
            "why" to "",
            "story" to story,
            "earlier" to Json.encodeToString(answers, earlier),
        ).joinToString("\n", "[[$TABLE]]\n", "\n") { (key, value) -> "$key = ${JsonPrimitive(value)}" }
}

/** Two packs with one mark have the same questions at the same places. Words and pictures may differ. */
internal fun EpisodePack.storyMark(): String = StructureHash.of(this).takeLast(MARK)

/** What the tool writes down for [item] of this pack before anybody binds it again. */
internal fun EpisodePack.ask(item: String): SecondWord {
    val open = SecondWord(item, storyMark(), emptyList())
    return open.copy(earlier = open.question?.let { interactions[it].options.map(OptionDef::targets) }.orEmpty())
}

/** The writer's answers. The last word on a beat counts. */
internal class SecondYes(
    private val words: List<SecondWord>,
) {
    /** False for what was said yes or no to, as long as it is still the same story. A later is asked again. */
    fun isOpen(
        pack: EpisodePack,
        item: String,
    ): Boolean =
        last(pack).none {
            it.item == item && it.story == pack.storyMark() &&
                it.said in setOf(Said.YES, Said.NO)
        }

    /** False when this story was never asked about [item], so that nothing is written into the file twice. */
    fun wasAsked(
        pack: EpisodePack,
        item: String,
    ): Boolean = last(pack).any { it.item == item && it.story == pack.storyMark() }

    /** A beat bound again keeps its earlier answers, because a save in the middle of the episode holds one of them. */
    fun apply(pack: EpisodePack): Outcome<EpisodePack> {
        val own = last(pack).filter { it.question != null }
        val faults = own.mapNotNull { word -> word.fault(pack)?.let { "$FILE: ${word.item} $it" } }
        if (faults.isNotEmpty()) {
            return Outcome.Err(
                faults.map { Problem(ProblemCode.BIND_INVALID, Severity.ERROR, it) },
            )
        }
        val yes = own.filter { it.said == Said.YES }.associateBy { it.question }
        if (yes.isEmpty()) return Outcome.Ok(pack)
        val questions =
            pack.interactions.mapIndexed {
                index,
                old,
                ->
                yes[index]?.let { old.keeping(it.earlier) } ?: old
            }
        return Outcome.Ok(pack.asking(questions))
    }

    private fun last(pack: EpisodePack) = words.filter { it.isAbout(pack) }.associateBy { it.item }.values

    private fun SecondWord.fault(pack: EpisodePack): String? {
        val same = story == pack.storyMark()
        val now =
            pack.interactions
                .getOrNull(checkNotNull(question))
                ?.options
                ?.map(OptionDef::targets)
        return when {
            said == Said.YES && !same -> "has a yes for a story that has changed since. Ask again."

            said == Said.YES && now?.gives(
                earlier,
            ) != true -> "would be right where an earlier answer was wrong. Bind it otherwise."

            said != Said.YES && same && now != earlier -> "was bound a second time without a yes."

            else -> null
        }
    }

    companion object {
        /** All episodes of [title] with what the writer said yes to. */
        fun over(
            title: Path,
            packs: List<EpisodePack>,
        ): Outcome<List<EpisodePack>> =
            read(title).flatMap { yes ->
                val done = packs.map(yes::apply)
                val problems = done.flatMap { it.problemsOrEmpty() }
                if (problems.isEmpty()) Outcome.Ok(done.mapNotNull { it.getOrNull() }) else Outcome.Err(problems)
            }

        fun read(title: Path): Outcome<SecondYes> {
            val path = title.resolve(FILE)
            if (Files.notExists(path)) return Outcome.Ok(SecondYes(emptyList()))
            return TomlSource.read(path).flatMap { source ->
                validate {
                    val rows =
                        (source.data[TABLE] as? JsonArray).orEmpty().map {
                            it as? JsonObject
                                ?: JsonObject(emptyMap())
                        }
                    SecondYes(
                        rows.mapIndexedNotNull { index, row ->
                            val word = row.word()
                            check(
                                word != null,
                                ProblemCode.BIND_INVALID,
                                SourceRef(FILE, source.line("$TABLE[$index]")),
                            ) {
                                "Expected item, answer (yes, no, later or empty), why with a yes or a no, story and earlier"
                            }
                            word
                        },
                    )
                }
            }
        }
    }
}

/** None of the earlier answers may now belong to another option. */
private fun List<List<Target>>.gives(earlier: List<List<Target>>): Boolean =
    size == earlier.size &&
        earlier.withIndex().all { (option, old) ->
            withIndex().none { (other, now) -> other != option && now.any(old::contains) }
        }

private fun InteractionDef.keeping(earlier: List<List<Target>>): InteractionDef =
    InteractionDef(
        present,
        tool,
        resolve,
        prompt,
        anchor,
        options.zip(earlier) { option, old ->
            with(
                option,
            ) { OptionDef(label, say, result, pins, (targets + old).distinct(), flags, meters, outcome, glyph) }
        },
        closesAt,
    )

private fun EpisodePack.asking(questions: List<InteractionDef>): EpisodePack =
    EpisodePack(header, ops, questions, pages, pins, places, assets, direction, infoPages).withHashes()

private fun JsonObject.word(): SecondWord? {
    val text = keys.associateWith { (this[it] as? JsonPrimitive)?.content.orEmpty() }
    val answer = text["answer"].orEmpty().ifBlank { "open" }
    val said = Said.entries.firstOrNull { it.name.lowercase() == answer.lowercase() } ?: return null
    val item = text["item"]?.takeIf(name::matches) ?: return null
    val why = text["why"].orEmpty()
    if (said in setOf(Said.YES, Said.NO) && why.isBlank()) return null
    return try {
        SecondWord(item, text.getValue("story"), Json.decodeFromString(answers, text.getValue("earlier")), said, why)
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: NoSuchElementException) {
        null
    }
}

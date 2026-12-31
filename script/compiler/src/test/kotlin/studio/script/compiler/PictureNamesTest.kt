package studio.script.compiler

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.bind.bindingKeys
import studio.script.compiler.check.FairPlay
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The writer calls a picture what he likes. Its name may be a word that stands somewhere in the bindings of tonight. */
@Suppress("MagicNumber") // There are hundreds of words, and nobody counts them.
class PictureNamesTest {
    /**
     * Yesterday a picture hung in the gallery for every head of the bindings, every key below one, every field of every
     * table and every form of answer. Tonight all those words stand in the pack, and the question asks for each picture.
     */
    @Test
    fun aPictureOfYesterdayIsMissedWhateverItIsCalled() {
        val words = words()
        assertTrue(words.size > 300, "${words.size}")
        assertTrue(words.containsAll(listOf("choice", "tool", "search", "asset", "detail", "wall", "poster")), "$words")
        val rows = words.joinToString("") { "[[photo]]\nasset = \"$it\"\nmade = \"1 Mar 2031, 05.02\"\n" }
        val title = SmallTitle("@ Tove\n06:09 Tove: Hello.", "@ Tove\n$ASK").bind(1, rows).bind(2, QUESTION)
        val spoken = JsonObject(words.associateWith { JsonPrimitive(it) })
        val quiet =
            words.filter { word ->
                val evenings = title.episodes.map { it.asking(AssetId(word), spoken) }
                val found = FairPlay.check(SeasonInput(title.source, title.season, evenings))
                found.none {
                    it.code == ProblemCode.STORY_ANSWER_ABSENT &&
                        "the picture $word comes only in" in it.message
                }
            }
        assertEquals(emptyList(), quiet, "nobody tells the writer that these are missing")
    }

    private fun words(): Set<String> {
        val blocks = bindingKeys.flatMap { (block, keys) -> block.split('.') + keys }
        val tables = StoryTables.all.run { episode + title }
        val typed =
            tables.flatMap {
                it.keys + it.table.name +
                    it.table.format.descriptor
                        .fields()
            }
        return (blocks + typed + TargetHeads.all.keys + TOOLS).filterTo(sortedSetOf()) {
            AssetId.of(it).getOrNull() !=
                null
        }
    }

    private fun SerialDescriptor.fields(depth: Int = 0): List<String> =
        if (depth > 9) emptyList() else elementNames + elementDescriptors.flatMap { it.fields(depth + 1) }

    private fun LoweredEpisode.asking(
        picture: AssetId,
        words: JsonObject,
    ): LoweredEpisode {
        val asked =
            pack.interactions.map {
                val right = it.options.first()
                val option =
                    OptionDef(right.label, right.say, right.result, targets = listOf(DetailTarget(picture, "made")))
                InteractionDef(it.present, it.tool, it.resolve, it.prompt, it.anchor, listOf(option), it.closesAt)
            }
        val spoken = pack.direction + ("words" to words)
        return copy(
            pack = pack.run { EpisodePack(header, ops, asked, pages, pins, places, assets, spoken, infoPages, tables) },
        )
    }

    private companion object {
        val TOOLS = listOf("search", "compare", "unlock", "watch", "retry", "commit", "tool", "action", "proof")
        const val ASK = "? What came?\n- [ok] The van => Yes.\n- [x] A bus => No."
        const val QUESTION =
            "[[choice]]\nat = \"What came\"\npresent = \"tool\"\ntool = \"search\"\n" +
                "[[choice.option]]\nat = \"The van\"\ntargets = ['text(\"van\")']\n" +
                "[[choice.option]]\nat = \"A bus\"\ntargets = ['text(\"bus\")']\n"
    }
}

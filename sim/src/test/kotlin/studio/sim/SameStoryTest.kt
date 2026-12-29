package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The mini episode has a comparison of two stills. Its second look asks the same thing in a room. */
@Suppress("MagicNumber") // Fixed walks and positions in the fixture.
internal class SameStoryTest {
    private val inputs = LocalSimulation.mini
    private val old = inputs.episodes.first()
    private val at = old.interactions.indexOfFirst { it.tool == "compare" }
    private val pc = old.ops.indexOfFirst { it is Op.Ask && it.interaction == at }
    private val room = old.with(tool = "place", fields = mapOf("missLimit" to JsonPrimitive(3))) { it.inTheRoom() }

    private fun OptionDef.inTheRoom() =
        with(targets = targets.map { Target.Hotspot(AssetId("room"), (it as Target.Hotspot).region) } + targets)

    private fun OptionDef.with(
        targets: List<Target> = this.targets,
        flags: List<FlagId> = this.flags,
    ) = OptionDef(label, say, result, pins, targets, flags, meters, outcome, glyph)

    private fun EpisodePack.with(
        tool: String? = interactions[at].tool,
        fields: Map<String, JsonPrimitive> = emptyMap(),
        ops: List<Op> = this.ops,
        closesAt: Int? = interactions[at].closesAt,
        options: (OptionDef) -> OptionDef? = { it },
    ): EpisodePack {
        val question = interactions[at]
        val next =
            InteractionDef(
                question.present,
                tool,
                question.resolve,
                question.prompt,
                question.anchor,
                question.options.mapNotNull(options),
                closesAt,
            )
        val key = "choice.$pc"
        val block = JsonObject(direction[key].orEmpty() + fields)
        val questions = interactions.mapIndexed { index, item -> if (index == at) next else item }
        return EpisodePack(header, ops, questions, pages, pins, places, assets, direction + (key to block))
    }

    private fun only(new: EpisodePack): String = sameStory(old, new).single().what

    @Test
    fun anotherPictureTellsTheSameStoryAndEveryWalkEndsInTheSameWorld() {
        assertEquals(emptyList(), sameStory(old, room))
        assertEquals(0, walksApart(inputs.title, old, room, walks = 200))
        assertEquals(0, savesApart(inputs.title, old, room, walks = 200))
    }

    @Test
    fun whatHappenedMayNotMove() {
        val late =
            old.ops.toMutableList().also { ops ->
                val index = ops.indexOfFirst { it is Op.Say && it.at != null }
                val say = ops[index] as Op.Say
                ops[index] = say.copy(at = null)
            }
        assertEquals("another minute", only(old.with(ops = late)))
        val first = old.interactions[at].options.first()
        assertEquals(
            "another consequence",
            only(
                old.with {
                    if (it ==
                        first
                    ) {
                        it.with(flags = listOf(FlagId("x")))
                    } else {
                        it
                    }
                },
            ),
        )
        assertEquals("it is asked or closed elsewhere", only(old.with(closesAt = pc.inc())))
        assertEquals("2 became 1", only(old.with { it.takeIf { option -> option == first } }))
    }

    @Test
    fun anAnswerMayMoveToTheRoomButNotToAnotherOption() {
        val (first, second) = old.interactions[at].options
        val both = old.with { if (it == first) it.with(first.targets + second.targets) else it }
        assertEquals("it took the answer of another option", only(both))
        val moved = old.with { option -> option.with(option.inTheRoom().targets.filterNot { it in option.targets }) }
        assertEquals(
            List(2) { "it lost the answer that older saves hold" },
            sameStory(old, moved).map(Difference::what),
        )
        assertTrue(savesApart(inputs.title, old, moved, walks = 50) > 0)
    }

    @Test
    fun aMissCostsWhatItCostBefore() {
        assertEquals(
            "a miss or a wait has another price",
            only(old.with(fields = mapOf("missCost" to JsonPrimitive(9)))),
        )
        assertEquals("the list opens elsewhere", only(old.with(fields = mapOf("missLimit" to JsonPrimitive(4)))))
    }
}

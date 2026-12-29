package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.check.mixedQuestions
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.script.model.scene.TapePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Lines of the script.
internal class PlaceRulesTest {
    private val room =
        with(MediaSample.room()) {
            val tape = listOf("near", "middle", "far").map { TapePoint(it, it, things.spots.first().at) }
            PlaceRef(id, label, floors, stands, RoomThings(things.spots, tape))
        }
    private val things = room.things.spots.map { spot(it.id) }
    private val stand = spot(room.stands.first().id)
    private val ends = room.things.tape.map { spot(it.id) }

    private fun spot(name: String) = Target.Hotspot(room.id, name)

    private fun said(vararg answers: Target): String? {
        val options = answers.map { OptionDef("This", targets = listOf(it)) }
        val question = InteractionDef(Presentation.TOOL, "place", Resolution.RETRY, "Which?", null, options)
        val ops = listOf(Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(MediaSample.header(), ops, listOf(question))
        val lowered = LoweredEpisode(pack, OpSourceMap(listOf(SourceRef("e3.story", 7), SourceRef("e3.story", 9))))
        val problem = lowered.mixedQuestions(listOf(room)).singleOrNull()
        assertEquals(problem?.let { 7 }, problem?.ref?.line)
        return problem?.message
    }

    @Test
    fun oneQuestionAsksForOneThing() {
        val length = SetOf(ends.take(2).toSet())
        for (fair in listOf(things, listOf(stand), listOf(length))) assertNull(said(*fair.toTypedArray()))
        assertEquals("Ask for one of these: a touch, a length", said(things.first(), length))
        assertNull(said(Target.Hotspot(AssetId("photo"), "face")), "a picture is not our question")
    }

    @Test
    fun aNameThatIsNoneOfTheThreeIsNamed() {
        val wrong =
            listOf(
                ends.first(),
                spot("cellar"),
                SetOf(setOf(ends.first())),
                SetOf(ends.take(2).toSet(), 1),
                SetOf(ends.toSet()),
                Target.Sequence(ends.take(2)),
                Target.Sequence(things),
            )
        val sentence = "Name a thing or a stand of a bound place, or two different points of its tape"
        for (target in wrong) assertEquals(sentence, said(things.first(), target), "$target")
    }
}

package studio.engine.night

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import kotlin.test.assertEquals

/** Which words count as the writer's, and on whose line they stand. */
internal class TimelineWordsTest {
    @Test
    fun aMessageStandsOnTheLineThatTheWriterHasGivenItsSender() {
        val porch = TimelineTable.Lane(LaneId("porch"), contact = ContactId(NEIGHBOUR.value))
        evening(nightTable.copy(lanes = nightTable.lanes + porch)) { night ->
            night.keep(HOME)
            assertEquals("porch 21:00 home", night.lines())
        }
    }

    @Test
    fun aClockIsNotToldByAPartOfTheSentence() {
        val clocks = nightTable.clocks.map { it.copy(told = Target.Message(NEIGHBOUR, "clock runs fast")) }
        evening(nightTable.copy(clocks = clocks)) { night ->
            night.goOn()
            assertEquals(emptyList(), night.board().clocks)
        }
    }

    @Test
    fun theSameWordsInAnotherChatAreNotTheFact() {
        val stop = nightTable.facts.last().copy(source = Target.Message(HIDDEN, HOME))
        evening(nightTable.copy(facts = nightTable.facts + stop)) { night ->
            night.keep(HOME)
            assertEquals("neighbour 21:00 home", night.lines())
        }
    }

    /** The phone draws a photo and never writes the word, so the line has its caption alone. */
    @Test
    fun aPhotoSpeaksThroughItsCaption() {
        val fact = nightTable.facts.last().copy(source = Target.Message(NEIGHBOUR, HOME))
        val pack = nightPack(nightTable.copy(facts = nightTable.facts + fact))
        val ops = pack.ops.map { if ((it as? Op.Say)?.body == Body.Text(HOME)) it.copy(body = PHOTO) else it }
        val drawn = with(pack) { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction) }
        Night(drawn.withTables(pack.tables)).use { night ->
            val rows =
                night.frame.view
                    .items(OpContext.InThread(NEIGHBOUR))
            night.play(Input.SavePin(NEIGHBOUR, rows.first { (it as? Item.Bubble)?.body is Body.Media }.seq))
            assertEquals("desk 21:15 home", night.lines())
        }
    }

    private fun evening(
        table: TimelineTable,
        test: (Night) -> Unit,
    ) = Night(nightPack(table)).use(test)

    private companion object {
        const val HOME = "home"
        val PHOTO = Body.Media("photo", caption = HOME)
    }
}

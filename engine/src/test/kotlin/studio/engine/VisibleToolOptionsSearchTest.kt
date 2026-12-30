package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.OptionView
import studio.engine.query.confirmSearchOption
import studio.engine.query.localToolOptions
import studio.engine.query.searchOptions
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class VisibleToolOptionsSearchTest : ToolOptionsRig() {
    @Test
    fun searchConfirmsTheRevealedMessageByAddressAndHidesShadowedLabels() {
        val options =
            listOf(
                option("Missing", Target.Message(thread.id, "unreleased")),
                option("Receipt", Target.Message(thread.id, "ticket")),
                option("Same row", Target.Message(thread.id, "platform")),
            )
        val fields = buildJsonObject { put("optionDelayMs", DELAY_MS) }
        open("search", options, fields).use { time ->
            val session = time.director
            val frame = session.state.value
            val message =
                frame.view
                    .items(chat)
                    .filterIsInstance<Item.Bubble>()
                    .last()
            val row = OptionView(SECOND, "Receipt", false)
            val receipts = mutableListOf<Boolean>()
            assertTrue(session.localToolOptions(frame, LIMIT, DELAY_MS).isEmpty())
            assertTrue(session.searchOptions(frame, LIMIT, DELAY_MS.dec()).isEmpty())
            assertEquals(listOf(row), session.searchOptions(frame, NONE, DELAY_MS))
            assertFalse(session.confirmSearchOption(frame.copy(), row, NONE, DELAY_MS, receipts::add))
            assertFalse(session.confirmSearchOption(frame, row.copy(tried = true), NONE, DELAY_MS, receipts::add))
            assertTrue(session.confirmSearchOption(frame, row, NONE, DELAY_MS, receipts::add))
            time.advanceUntilIdle()
            assertTrue(session.searchOptions(frame, NONE, DELAY_MS).isEmpty())
            assertEquals(listOf(true), receipts)
            assertEquals(Input.Choose(FIRST, SECOND), session.journal.inputs.single())
        }
    }

    @Test
    fun searchWithoutMessagesRequiresAnInstalledAppOrNonemptyWords() {
        val text = Target.Text("platform")
        val options =
            listOf(
                option("Missing", Target.App(AppId("absent"))),
                option("Station", text),
                option("Blank", Target.Text(" ")),
            )
        val fields = buildJsonObject { put("missLimit", LIMIT) }
        open("search", options, fields).use { time ->
            val session = time.director
            val frame = session.state.value
            val row = OptionView(SECOND, "Station", false)
            assertTrue(session.searchOptions(frame, LIMIT.dec(), DELAY_MS).isEmpty())
            assertEquals(listOf(row), session.searchOptions(frame, LIMIT, NO_TIME))
            assertTrue(session.confirmSearchOption(frame, row, LIMIT, NO_TIME) { assertTrue(it) })
            time.advanceUntilIdle()
            // Persist the selected option without the player's search text.
            assertEquals(Input.Choose(FIRST, SECOND), session.journal.inputs.single())
        }
    }

    /** Whoever cannot find or touch the row gets the list too. It says nothing of a paper, a line or a clue he cannot reach. */
    @Test
    fun searchListsTheLineTheRowAndTheFileThatLieOpen() {
        val (open, closed) = files.files.map { it.id }
        val gate = files.files.last().id
        val eight = StoryClock(EIGHT)
        val reached =
            listOf(
                option("Line", Target.Line(open, SECOND)),
                option("Row", LogRowTarget(gate, SECOND)),
                option("Gap", Target.Time(eight, StoryClock(NINE))),
                option("File", Target.File(open)),
                option("Pin", Target.Pin(ticket)),
                option("Message", Target.Message(thread.id, "platform")),
            )
        val hidden =
            listOf(
                Target.Line(open, LIMIT),
                Target.Line(closed, SECOND),
                LogRowTarget(gate, LENGTH),
                Target.Time(eight, StoryClock(LENGTH)),
                Target.File(closed),
                Target.Pin(PinId("later")),
                Target.Message(thread.id, "unreleased"),
            ).map { option("Hidden", it) }
        val fields = buildJsonObject { put("missLimit", LIMIT) }
        for (choices in listOf(reached, reached.dropLast(SECOND))) {
            choices.indices.forEach { place ->
                open("search", choices + hidden, fields).use { time ->
                    val session = time.director
                    val frame = session.state.value
                    assertTrue(session.searchOptions(frame, LIMIT.dec(), DELAY_MS).isEmpty())
                    val rows = session.searchOptions(frame, LIMIT, NO_TIME)
                    assertEquals(choices.map { it.label }, rows.map { it.label })
                    assertTrue(session.confirmSearchOption(frame, rows[place], LIMIT, NO_TIME) { assertTrue(it) })
                    time.advanceUntilIdle()
                    assertEquals(Input.Choose(FIRST, place), session.journal.inputs.single())
                }
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val NONE = 0
        const val EIGHT = 480
        const val NINE = 540
        const val LIMIT = 2
        const val LENGTH = 10
        const val NO_TIME = 0L
        const val DELAY_MS = 900L
    }
}

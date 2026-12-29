package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Pace
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.confirmSearchOption
import studio.engine.query.localToolOptions
import studio.engine.query.searchOptions
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class VisibleToolOptionsTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val ticket = PinId("ticket")
    private val map = PinId("map")
    private val held = listOf(ticket, map)
    private val pinOptions =
        listOf(
            option("Map", Target.Pin(map)),
            option("Ticket", Target.Pin(ticket)),
            option("Duplicate", Target.Pin(ticket)),
        )

    @Test
    fun delayedClockOmitsHeldPinsOutsideTheArtifact() {
        val fields =
            buildJsonObject {
                put("artifact", "pins(ticket)")
                put("optionDelayMs", DELAY_MS)
            }
        open("clock", pinOptions, fields).use { time ->
            val session = time.director
            val frame = session.state.value
            val row = OptionView(SECOND, "Ticket", false)
            val receipts = mutableListOf<Boolean>()
            assertTrue(session.localToolOptions(frame, LIMIT, DELAY_MS.dec()).isEmpty())
            assertEquals(listOf(row), session.localToolOptions(frame, NONE, DELAY_MS))
            assertTrue(session.localToolOptions(frame.copy(), NONE, DELAY_MS).isEmpty())
            val forged = OptionView(FIRST, "Map", false)
            assertFalse(session.confirmLocalToolOption(frame, forged, NONE, DELAY_MS, receipts::add))
            assertFalse(session.confirmLocalToolOption(frame, row, NONE, DELAY_MS.dec(), receipts::add))
            assertTrue(session.confirmLocalToolOption(frame, row, NONE, DELAY_MS, receipts::add))
            time.advanceUntilIdle()
            assertFalse(session.confirmLocalToolOption(frame, row, NONE, DELAY_MS, receipts::add))
            assertEquals(listOf(true), receipts)
            assertEquals(Input.Submit(FIRST, Target.Pin(ticket)), session.journal.inputs.single())
        }
    }

    /** The page of such a clock is empty: nobody can point at a time, so nobody can miss three times either. */
    @Test
    fun aClockWithoutAPaperOffersItsListAtOnce() {
        val eight = Target.Time(StoryClock(EIGHT), StoryClock(EIGHT))
        val answers = listOf(option("At eight", eight), option("Later", Target.Pin(map)))
        open("clock", answers, buildJsonObject {}).use { time ->
            val shown = checkNotNull(time.director.state.value.interaction).options
            assertEquals(listOf("At eight", "Later"), shown.map { it.label })
        }
        open("clock", pinOptions, buildJsonObject { put("artifact", "pins(ticket)") }).use { time ->
            assertTrue(checkNotNull(time.director.state.value.interaction).options.isEmpty())
        }
    }

    @Test
    fun aCountedClockRequiresEveryNamedPinExactlyOnce() {
        fun rows(artifact: String): List<OptionView> {
            val fields =
                buildJsonObject {
                    put("artifact", artifact)
                    put("missLimit", LIMIT)
                }
            return open("clock", pinOptions, fields).use { time ->
                val session = time.director
                val frame = session.state.value
                assertTrue(session.localToolOptions(frame, LIMIT.dec(), DELAY_MS).isEmpty())
                session.localToolOptions(frame, LIMIT, NO_TIME)
            }
        }
        assertEquals(listOf("Map", "Ticket"), rows("pins(ticket,map)").map { it.label })
        assertTrue(rows("pins(ticket,later)").isEmpty())
        assertTrue(rows("pins(ticket,ticket)").isEmpty())
    }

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
            assertEquals(Input.Submit(FIRST, thread.id, message.seq), session.journal.inputs.single())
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

    /** Two of three are enough, and the third was never delivered. The list may not hide the right row for that. */
    @Test
    fun aSetThatNeedsFewerThingsIsListedWithoutTheMissingOne() {
        val parts =
            listOf(
                "platform",
                "ticket",
                "unreleased",
            ).mapTo(linkedSetOf<Target>()) { Target.Message(thread.id, it) }
        val sources = parts.take(SECOND) + Target.Pin(ticket) + parts.last()
        val fields = buildJsonObject { put("missLimit", LIMIT) }

        fun rows(enough: Int): List<String> {
            val options = listOf(option("Two of them", SetOf(sources.toSet(), enough)), option("Map", Target.Pin(map)))
            return open("exhibit", options, fields).use { time ->
                time.director.localToolOptions(time.director.state.value, LIMIT, NO_TIME).map { it.label }
            }
        }
        assertEquals(listOf("Two of them", "Map"), rows(LIMIT))
        assertEquals(listOf("Map"), rows(sources.size))
    }

    private fun option(
        label: String,
        target: Target,
    ) = OptionDef(label, targets = listOf(target))

    private fun open(
        tool: String,
        options: List<OptionDef>,
        fields: JsonObject,
    ): SessionClock {
        val title = fixture.first
        val me =
            title.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        val sender = thread.members.first { it != me }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, options)
        val before =
            listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Platform ticket"))) +
                held.map { Op.Grant(it, GrantMode.AUTO) }
        val episode =
            EpisodePack(
                fixture.second.header,
                before + Op.Ask(FIRST) + Op.Lock("End", true),
                listOf(question),
                pins = (held + PinId("later")).map { PinDef(it, it.value, "") },
                direction = mapOf("choice.${before.size}" to fields),
            )
        return (title to episode).sessionClock().also { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertEquals(tool, assertNotNull(time.director.state.value.interaction).tool)
        }
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val NONE = 0
        const val EIGHT = 480
        const val LIMIT = 2
        const val NO_TIME = 0L
        const val DELAY_MS = 900L
    }
}

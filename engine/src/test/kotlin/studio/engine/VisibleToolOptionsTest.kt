package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class VisibleToolOptionsTest : ToolOptionsRig() {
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
            assertEquals(Input.Choose(FIRST, SECOND), session.journal.inputs.single())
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

    /** A pin he does not hold, a paper that is not open yet, and what belongs to one of them: he cannot hand it in. */
    @Test
    fun aSetIsListedWithoutWhatHeMayNotHandInYet() {
        val (open, closed) = files.files.map { Target.File(it.id) }
        val later = Target.Pin(PinId("later"))
        val fields = buildJsonObject { put("missLimit", LIMIT) }
        val own = listOf(Target.Message(thread.id, "ticket"), open)
        for (missing in listOf(later, closed, Details(later), Details(closed), Phrase(later, "words"))) {
            for ((enough, label) in listOf(own.size to "Enough", own.size.inc() to null)) {
                val set = option("Enough", SetOf((own + missing).toSet(), enough))
                open("exhibit", listOf(set, option("Map", Target.Pin(map))), fields).use { time ->
                    val session = time.director
                    val frame = session.state.value
                    val rows = session.localToolOptions(frame, LIMIT, NO_TIME)
                    assertEquals(listOfNotNull(label, "Map"), rows.map { it.label }, "$missing")
                    val receipts = mutableListOf<Boolean>()
                    assertTrue(session.confirmLocalToolOption(frame, rows.first(), LIMIT, NO_TIME, receipts::add))
                    time.advanceUntilIdle()
                    assertEquals(listOf(true), receipts)
                }
            }
        }
    }

    /** Two notes of the same length read alike in the list of his things. The answer still means one of them. */
    @Test
    fun theListHoldsTheRightVoiceNote() {
        val notes =
            listOf(
                "he left at nine",
                "nobody left",
            ).map { Body.Media("voice", seconds = LENGTH, transcript = it) }
        val fields = buildJsonObject { put("missLimit", LIMIT) }
        for ((place, note) in notes.withIndex()) {
            val options = notes.map { option(it.words(), Target.Message(thread.id, it.words())) }
            open("exhibit", options, fields, notes).use { time ->
                val session = time.director
                val frame = session.state.value
                val rows = session.localToolOptions(frame, LIMIT, NO_TIME)
                assertEquals(notes.map { it.words() }, rows.map { it.label })
                assertTrue(session.confirmLocalToolOption(frame, rows[place], LIMIT, NO_TIME) {})
                time.advanceUntilIdle()
                assertEquals(Input.Choose(FIRST, place), session.journal.inputs.single(), note.words())
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val NONE = 0
        const val EIGHT = 480
        const val LIMIT = 2
        const val LENGTH = 10
        const val NO_TIME = 0L
        const val DELAY_MS = 900L
    }
}

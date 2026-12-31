package studio.engine

import kotlinx.serialization.json.JsonObject
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.stretch
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.HALF
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.director.PacingMath
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real time runs on the phone it was written for. On another one nobody sees it, and there it stands still. */
internal class PhonesClockTest {
    private val two = TwoPhones()
    private val hour = two.hour

    /** Half an hour in ten minutes on the first phone, broken off after the first line by a visit to the second. */
    private val ops =
        listOf(
            Op.Enter(hour.old),
            hour.line(hour.old, "Start", ELEVEN),
            hour.handOver(KIT, ELEVEN + LATER),
            Op.Enter(hour.one),
            hour.line(hour.one, "Far", ELEVEN + LATER + SINGLE.toLong()),
            hour.handOver(ASH, ELEVEN + TEN),
            Op.Enter(hour.old),
            hour.line(hour.old, "On time", ELEVEN + TEN + TEN),
            hour.line(hour.old, "In the same minute", ELEVEN + TEN + TEN),
            Op.Lock("End", true),
        )
    private val evening = directed(ops, "stage.$SINGLE" to stretch("11:30", CAP_MS / SECOND))

    private fun directed(
        ops: List<Op>,
        vararg fields: Pair<String, JsonObject>,
        questions: List<InteractionDef> = emptyList(),
    ): EpisodePack {
        val plain = hour.phones(ops)
        return EpisodePack(plain.header, plain.ops, questions, direction = mapOf(*fields)).withTables(plain.tables)
    }

    private val SessionState.leftMs: Long? get() = director.span?.remainingMs

    @Test
    fun aStretchStandsStillWithItsPhoneAndGoesOnThere() {
        (two.title() to evening).sessionClock().use { time ->
            time.director.intent(Intent.Unlock())
            time.advance(VISIT_MS)
            val frames = time.timeline()
            val began = frames.first { it.state.director.span != null }
            assertEquals(CAP_MS, began.state.leftMs)
            val change = frames.first { held(it.state) == KIT }
            time.director.intent(Intent.Unlock())
            time.advance(VISIT_MS)
            val away = time.timeline().map { it.state }.filter { held(it) == KIT }
            assertTrue(away.any { "Far" in it.texts(hour.one) })
            assertTrue(away.all { it.director.span == null })
            assertEquals(ASH, held(time.director.state.value))
            val left = CAP_MS - (change.atMs - began.atMs)
            assertEquals(left, time.director.state.value.leftMs)
            val again = time.nowMs
            time.director.intent(Intent.Unlock())
            time.advance(CAP_MS)
            // Twenty of the thirty minutes: the line comes when a third of the time is left, not one gap after the change.
            val line = time.timeline().first { "On time" in it.state.texts(hour.old) }
            assertEquals(left - CAP_MS / THIRDS, line.atMs - again)
            // Only a later minute is a moment to keep. This one is written while he looks on.
            val next = time.timeline().first { "In the same minute" in it.state.texts(hour.old) }
            assertTrue(next.atMs > line.atMs)
        }
    }

    @Test
    fun aGameClosedOnTheOtherPhoneKeepsIt() {
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            source = SamplePacks { _, _ -> two.title() to evening.withHashes() },
        ).use { rig ->
            var session = rig.open()
            session.intent(Intent.Unlock())
            while (held(session.state.value) == ASH) rig.time.advance(STEP_MS)
            rig.close(session)
            session = rig.open()
            rig.time.advanceUntilIdle()
            assertEquals(KIT, held(session.state.value))
            assertNull(session.state.value.director.span)
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            assertEquals(ASH, held(session.state.value))
            val left = assertNotNull(session.state.value.leftMs)
            assertTrue(left < CAP_MS && left > CAP_MS - VISIT_MS, "$left")
            rig.close(session)
        }
    }

    /** No script asks on a phone that lies elsewhere. If a pack does, no clock shows, and the story does not stand still. */
    @Test
    fun aDeadlineOnThePhoneThatLiesElsewhereRunsOutUnseen() {
        val options = listOf("Now", "Late").map { OptionDef(it) }
        val asked = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, options)
        for ((chat, shown) in listOf(hour.old to false, hour.one to true)) {
            val before = listOf(Op.Enter(hour.old), hour.line(hour.old, "Before", ELEVEN), hour.handOver(KIT, ELEVEN))
            val ask = before + listOf(Op.Enter(hour.one), hour.line(hour.one, "Here"), Op.Enter(chat))
            val pack =
                directed(
                    ask + Op.Ask(START) + Op.Lock("End", true),
                    "choice.${ask.size}" to seconds(HALF.toInt()),
                    questions = listOf(asked),
                )
            (two.title() to pack).sessionClock().use { time ->
                time.perform(Intent.Unlock())
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(chat))
                assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
                assertEquals(shown, time.timeline().any { it.state.director.deadline != null })
            }
        }
    }

    /** He is still behind the lines when the phone goes out of his hand. That holds up no question on the next one. */
    @Test
    fun theTimeToReadBeginsAgainOnTheNextPhone() {
        val many =
            List(
                TEN.toInt(),
            ) { hour.line(hour.old, "The gate was shut at nine and the bill says ten past nine. ".repeat(THIRDS)) }
        val next =
            listOf(hour.handOver(KIT, ELEVEN), Op.Enter(hour.one), hour.line(hour.one, "Far"), Op.Lock("End", true))
        val title = two.title()
        (title to directed(listOf(Op.Enter(hour.old)) + many + next)).sessionClock().use { time ->
            for (chat in listOf(hour.old, hour.one)) {
                time.director.intent(Intent.Unlock())
                time.director.intent(Intent.Focus(chat))
                val here = held(time.director.state.value)
                while (held(time.director.state.value) == here && time.nowMs < CAP_MS) time.advance(STEP_MS)
            }
            val far = time.timeline().first { "Far" in it.state.texts(hour.one) }
            val alone = PacingMath(title.manifest.pacing, title.cast).readingFor("Far")
            assertEquals(far.atMs + alone, far.state.director.readUntilMs)
        }
    }

    private companion object {
        const val LATER = 40L
        const val TEN = 10L
        const val THIRDS = 3
        const val SECOND = 1_000.0
        const val CAP_MS = 600_000L
        const val VISIT_MS = 120_000L
        const val STEP_MS = 100L
    }
}

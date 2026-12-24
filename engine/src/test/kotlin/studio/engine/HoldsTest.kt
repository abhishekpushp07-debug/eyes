package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.HoldPlan
import studio.engine.director.Holds
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.vm.Emit
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class HoldsTest {
    private val fixture = sample()
    private val title = fixture.first
    private val profile = title.manifest.pacing
    private val pacing = PacingMath(profile, title.cast)
    private val holds = Holds(pacing)

    @Test
    fun oneWrittenMinuteUsesExactlyOneSilenceAndLongerGapsAreCompressed() {
        val pack = EpisodePack(fixture.second.header, listOf(Op.Hold(MINUTE), Op.Lock("End", true)))
        val step = CheckedVm.run(pack, World.start(title, pack))
        val minutes =
            step.emits
                .filterIsInstance<Emit.Held>()
                .single()
                .storyMinutes
        assertEquals(profile.silenceMs, holds.silence(minutes))
        assertEquals((profile.silenceMs * profile.fastMultiplier).roundToLong(), holds.silence(minutes, Pace.FAST))
        val half = Holds(PacingMath(profile.copy(fastMultiplier = HALF), title.cast))
        assertEquals((profile.silenceMs * HALF).roundToLong(), half.silence(minutes, Pace.FAST))
        assertEquals(NONE, holds.silence(minutes, Pace.INSTANT))
        for (minutesWritten in MINUTE.inc()..SHORT_GAP) {
            val ratio = pacing.compressed(minutesWritten.toLong()).toDouble() / pacing.compressed(MINUTE.toLong())
            assertEquals((profile.silenceMs * ratio).roundToLong(), holds.silence(minutesWritten))
        }
        assertTrue(holds.silence(HOUR) > profile.silenceMs)
        assertTrue(holds.silence(HOUR) < profile.silenceMs * HOUR)
    }

    @Test
    fun twoEightSecondHoldsShareTwelveFixedSecondsAndPauseIsAlwaysSkippable() {
        val held = buildJsonObject { put("hold", SECONDS) }
        val pause = buildJsonObject { put("pause", PAUSE_SECONDS) }
        val direction = mapOf("stage.$FIRST" to held, "stage.$SECOND" to held, "stage.$THIRD" to pause)
        val pack = EpisodePack(fixture.second.header, fixture.second.ops, direction = direction)
        assertEquals(HoldPlan(EIGHT, NONE), holds.before(pack, FIRST))
        assertEquals(HoldPlan(FOUR, FOUR), holds.before(pack, SECOND))
        assertEquals(HoldPlan(NONE, PAUSE_MS), holds.before(pack, THIRD))
        assertEquals(HoldPlan(NONE, EIGHT), holds.before(pack, FIRST))
        holds.reset()
        assertEquals(HoldPlan(EIGHT, NONE), holds.before(pack, FIRST))
    }

    private companion object {
        const val MINUTE = 1
        const val HOUR = 60
        const val SHORT_GAP = 5
        const val HALF = 0.5
        const val SECONDS = 8
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
        const val EIGHT = 8_000L
        const val FOUR = 4_000L
        const val NONE = 0L
        const val PAUSE_SECONDS = 1.5
        const val PAUSE_MS = 1_500L
    }
}

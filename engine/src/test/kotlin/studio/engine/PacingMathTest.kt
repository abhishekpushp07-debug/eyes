package studio.engine

import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.Curve
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.TypingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.SayMeta
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PacingMathTest {
    private val speaker = ContactId("speaker")
    private val other = ContactId("other")
    private val silent = ContactId("silent")
    private val player = ContactId("player")
    private val cast =
        Cast(
            listOf(
                Contact(speaker, "Speaker", typing = TypingProfile(cps = SPEED, burstGapMs = BURST)),
                Contact(other, "System", kind = ContactKind.SYSTEM),
                Contact(silent, "Silent", typing = TypingProfile(indicator = false)),
                Contact(player, "Me", kind = ContactKind.ME),
            ),
        )
    private val profile = PacingProfile()
    private val pacing = PacingMath(profile, cast)
    private val short = Item.Bubble(FIRST, StoryInstant(ZERO), speaker, Body.Text("I am in"))

    @Test
    fun typingIsClampedAndCountsGraphemes() {
        assertEquals(profile.minTypingMs, pacing.typingFor(short))
        val long = short.copy(body = Body.Text(List(WORDS) { "word" }.joinToString(" ")))
        assertEquals(profile.maxTypingMs, pacing.typingFor(long))
        val clusters = short.copy(body = Body.Text("👩‍💻".repeat(SPEED.toInt())))
        assertEquals(SECOND, pacing.typingFor(clusters))
        assertEquals(profile.minTypingMs, pacing.typingFor(short.copy(body = Body.Media("photo"))))
        for (from in listOf(other, silent, player)) assertEquals(ZERO, pacing.typingFor(short.copy(from = from)))
        assertEquals(ZERO, pacing.typingFor(long, Pace.INSTANT))
        val setLastNight = long.copy(meta = SayMeta(setAt = StoryInstant(ZERO)))
        assertEquals(ZERO, pacing.typingFor(setLastNight), "Nobody types a line that sends itself")
    }

    @Test
    fun aPositiveStoryGapTakesPrecedenceOverTheShortBurstGap() {
        val soon = pacing.gapBefore(short.copy(at = StoryInstant(MINUTE)), short)
        val late = pacing.gapBefore(short.copy(at = StoryInstant(TWO_HOURS)), short)
        assertTrue(soon in profile.floorMs..profile.ceilMs && late in profile.floorMs..profile.ceilMs)
        assertTrue(late > soon)
        assertEquals(Curve.compressGap(MINUTE, profile.floorMs, profile.ceilMs, profile.scale), soon)
        assertEquals(profile.bubbleGapMs, pacing.gapBefore(short, null))
        assertEquals(profile.bubbleGapMs, pacing.gapBefore(short.copy(at = null, from = other), short))
        assertEquals(BURST, pacing.gapBefore(short, short))
        assertEquals(ZERO, pacing.gapBefore(short, short, Pace.INSTANT))
    }

    @Test
    fun datesDoNotAddAWaitBeforeOrAfterAnOldMessage() {
        val dated = short.copy(meta = SayMeta(dated = true))
        val live = short.copy(at = StoryInstant(TWO_HOURS))
        assertEquals(BURST, pacing.gapBefore(live, dated))
        assertEquals(BURST, pacing.gapBefore(live.copy(meta = dated.meta), short))
    }

    @Test
    fun fastUsesTheTwoConfiguredFactorsAndHalvesAllTwentySamplesAtHalfSpeed() {
        val half = PacingMath(profile.copy(fastMultiplier = HALF, fastTypingMultiplier = HALF), cast)
        repeat(SAMPLES) { index ->
            val item = short.copy(at = StoryInstant(index.inc().toLong()), body = Body.Text("word ".repeat(index)))
            val gap = pacing.gapBefore(item, short)
            val typing = pacing.typingFor(item)
            assertEquals((gap * profile.fastMultiplier).roundToLong(), pacing.gapBefore(item, short, Pace.FAST))
            assertEquals((typing * profile.fastTypingMultiplier).roundToLong(), pacing.typingFor(item, Pace.FAST))
            assertEquals((gap * HALF).roundToLong(), half.gapBefore(item, short, Pace.FAST))
            assertEquals((typing * HALF).roundToLong(), half.typingFor(item, Pace.FAST))
        }
    }

    private companion object {
        const val FIRST = 1
        const val ZERO = 0L
        const val SPEED = 24.0
        const val SECOND = 1_000L
        const val BURST = 120L
        const val MINUTE = 1L
        const val TWO_HOURS = 120L
        const val WORDS = 60
        const val HALF = 0.5
        const val SAMPLES = 20
    }
}

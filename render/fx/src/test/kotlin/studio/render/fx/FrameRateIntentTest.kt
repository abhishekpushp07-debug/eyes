package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.render.fx.rate.FrameRateIntent
import studio.render.fx.rate.Rate

internal class FrameRateIntentTest {
    @Test
    fun boostAndStaticScreensNeverOverrideThePlatform() {
        for (kind in FrameRateIntent.entries) {
            val expected =
                when (kind) {
                    FrameRateIntent.GRAIN, FrameRateIntent.CLOCK -> Rate.LOW
                    FrameRateIntent.TYPING_DOTS, FrameRateIntent.WAVEFORM -> Rate.NORMAL
                    else -> Rate.NONE
                }
            assertEquals(expected, kind.rate(CURRENT, true))
            assertEquals(Rate.NONE, kind.rate(OLD, true))
            assertEquals(Rate.NONE, kind.rate(CURRENT, false))
        }
    }

    private companion object {
        const val CURRENT = 35
        const val OLD = 34
    }
}

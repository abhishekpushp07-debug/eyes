package studio.render.fx

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.render.fx.rate.FrameRateIntent
import studio.render.fx.rate.Rate
import studio.render.fx.rate.motionRate
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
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
            assertSame(Modifier, Modifier.motionRate(kind, true, OLD))
            assertEquals(Rate.NONE, kind.rate(CURRENT, false))
        }
    }

    @Test
    fun readingComposesWithoutARecurringFrameRequest() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            var requests = NONE
            val clock = BroadcastFrameClock { requests++ }
            val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
            val recomposer = Recomposer(scope.coroutineContext)
            val view = ComposeView(activity.get())
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
            try {
                view.setContent { Box(Modifier.motionRate(FrameRateIntent.READING, running = false)) }
                val main = shadowOf(Looper.getMainLooper())
                main.idle()
                clock.sendFrame(START)
                main.idle()
                requests = NONE
                main.idleFor(Duration.ofSeconds(READ_SECONDS))
                assertEquals(NONE, requests)
            } finally {
                view.disposeComposition()
                recomposer.cancel()
                scope.cancel()
            }
        }
    }

    private companion object {
        const val START = 0L
        const val NONE = 0
        const val READ_SECONDS = 2L
        const val CURRENT = 35
        const val OLD = 34
    }
}

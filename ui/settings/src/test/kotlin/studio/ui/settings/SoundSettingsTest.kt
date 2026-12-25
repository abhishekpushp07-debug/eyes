package studio.ui.settings

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SoundSettingsTest {
    private val frames = ViewFrames()
    private val initial = HubSettings(lightHaptics = true)
    private val changes = mutableListOf<HubSettings>()
    private val samples = mutableListOf<Pair<SoundChannel, Float>>()

    @Test
    fun voiceChangesOnceAndGameSoundPreservesVibrationAndSilentEdits() {
        withControls { view ->
            view.adjust("Voices", LEVEL)
            val adjusted = initial.copy(voiceVolume = LEVEL)
            assertEquals(listOf(adjusted), changes)
            view.toggleMaster()
            val muted = adjusted.copy(soundEnabled = false)
            assertEquals(muted, changes.last())
            view.adjust("Voices", QUIET)
            assertEquals(muted.copy(voiceVolume = QUIET), changes.last())
            view.toggleMaster()
            assertEquals(initial.copy(voiceVolume = QUIET), changes.last())
            assertEquals(CHANGES, changes.size)
            assertEquals(listOf(SoundChannel.VOICES to LEVEL), samples)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun eachDragUpdatesOnlyItsChannelAndPreviewsOnceOnRelease() {
        withControls { view ->
            var expected = initial
            val previews = mutableListOf<Pair<SoundChannel, Float>>()
            for ((name, channel) in sliders) {
                val gain = view.drag(name)
                expected = expected.adjusted(channel, gain)
                previews += channel to gain
                assertEquals(previews.size, changes.size)
                assertEquals(expected, changes.last())
                assertEquals(previews, samples)
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-mdpi")
    fun mutedSlidersKeepTheirAccessibleActionsAndNeverPreview() {
        withControls { view ->
            view.toggleMaster()
            var expected = initial.copy(soundEnabled = false)
            assertEquals(listOf(expected), changes)
            for ((name, channel) in sliders) {
                expected = expected.adjusted(channel, view.drag(name))
                assertEquals(expected, changes.last())
                view.adjust(name, QUIET)
                expected = expected.adjusted(channel, QUIET)
                assertEquals(expected, changes.last())
                for ((label, gain) in listOf("Mute" to SILENT, "Full volume" to FULL)) {
                    val slider = view.slider(name)
                    val custom = checkNotNull(slider.config.getOrNull(SemanticsActions.CustomActions)).single()
                    assertEquals(label, custom.label)
                    assertTrue(custom.action())
                    expected = expected.adjusted(channel, gain)
                    assertEquals(expected, changes.last())
                    assertTrue(SemanticsActions.SetProgress in view.slider(name).config)
                }
            }
            view.toggleMaster()
            assertEquals(initial, changes.last())
            assertTrue(samples.isEmpty())
        }
    }

    private fun HubSettings.adjusted(
        channel: SoundChannel,
        value: Float,
    ) = when (channel) {
        SoundChannel.INTERFACE -> copy(interfaceVolume = value)
        SoundChannel.VOICES -> copy(voiceVolume = value)
        SoundChannel.ATMOSPHERE -> copy(ambienceVolume = value)
    }

    private fun withControls(check: (ComposeView) -> Unit) {
        frames.mount { view ->
            val settings = mutableStateOf(initial)
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(
                        LocalSoundPreview provides {
                            channel,
                            gain,
                            ->
                            samples += channel to gain
                        },
                    ) {
                        SoundSettings(settings.value) {
                            settings.value = it
                            changes += it
                        }
                    }
                }
            }
            check(view)
        }
    }

    private fun ComposeView.drag(name: String): Float {
        val bounds = slider(name).boundsInRoot
        val writes = changes.size
        val previews = samples.size
        val start = SystemClock.uptimeMillis()

        fun touch(
            action: Int,
            fraction: Float,
        ) {
            val x = bounds.left + fraction * bounds.width
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, bounds.center.y, ORIGIN)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            frames.advance(FRAME)
        }

        touch(MotionEvent.ACTION_DOWN, START)
        touch(MotionEvent.ACTION_MOVE, LEVEL)
        val middle = slider(name).config[SemanticsProperties.ProgressBarRangeInfo].current
        touch(MotionEvent.ACTION_MOVE, QUIET)
        val gain = slider(name).config[SemanticsProperties.ProgressBarRangeInfo].current
        assertTrue(gain > SILENT && gain < FULL)
        assertEquals(LEVEL - QUIET, middle - gain, FULL / bounds.width)
        assertEquals(writes, changes.size)
        assertEquals(previews, samples.size)
        touch(MotionEvent.ACTION_UP, QUIET)
        controls()
        assertEquals(writes.inc(), changes.size)
        return gain
    }

    private fun ComposeView.controls() =
        run {
            frames.advance(FRAME)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
            (getChildAt(ORIGIN) as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        }

    private fun ComposeView.toggleMaster() {
        val row =
            controls().single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == "Game sound" } &&
                    SemanticsActions.OnClick in node.config
            }
        val click = checkNotNull(row.config.getOrNull(SemanticsActions.OnClick)?.action)
        assertTrue(click())
    }

    private fun ComposeView.slider(name: String) =
        controls().single { name in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    private fun ComposeView.adjust(
        name: String,
        level: Float,
    ) {
        val change = checkNotNull(slider(name).config.getOrNull(SemanticsActions.SetProgress)?.action)
        assertTrue(change(level))
    }

    private companion object {
        val sliders =
            listOf(
                "Interface" to SoundChannel.INTERFACE,
                "Voices" to SoundChannel.VOICES,
                "Atmosphere" to SoundChannel.ATMOSPHERE,
            )
        const val SILENT = 0f
        const val FULL = 1f
        const val START = 0.85f
        const val ORIGIN = 0
        const val WIDTH = 412
        const val HEIGHT = 780
        const val FRAME = 32L
        const val LEVEL = 0.6f
        const val QUIET = 0.3f
        const val CHANGES = 4
    }
}

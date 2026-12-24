package studio.ui.hub

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.hub.settings.LocalSoundPreview
import studio.ui.hub.settings.SoundChannel
import studio.ui.hub.settings.SoundSettings
import studio.ui.kit.StudioTheme
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SoundSettingsTest {
    private val initial = HubSettings(lightHaptics = true)
    private val changes = mutableListOf<HubSettings>()
    private val samples = mutableListOf<Pair<SoundChannel, Float>>()

    @Test
    fun voiceChangesOnceAndGameSoundPreservesVibrationAndSilentEdits() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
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
            view.adjustVoices(LEVEL)
            val adjusted = initial.copy(voiceVolume = LEVEL)
            assertEquals(listOf(adjusted), changes)
            view.toggleMaster()
            val muted = adjusted.copy(soundEnabled = false)
            assertEquals(muted, changes.last())
            view.adjustVoices(QUIET)
            assertEquals(muted.copy(voiceVolume = QUIET), changes.last())
            view.toggleMaster()
            assertEquals(initial.copy(voiceVolume = QUIET), changes.last())
            assertEquals(CHANGES, changes.size)
            assertEquals(listOf(SoundChannel.VOICES to LEVEL), samples)
        }
    }

    private fun ComposeView.controls() =
        run {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME))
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

    private fun ComposeView.adjustVoices(level: Float) {
        val slider =
            controls().single {
                "Voices" in
                    it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        val change = checkNotNull(slider.config.getOrNull(SemanticsActions.SetProgress)?.action)
        assertTrue(change(level))
    }

    private companion object {
        const val ORIGIN = 0
        const val WIDTH = 412
        const val HEIGHT = 780
        const val FRAME = 32L
        const val LEVEL = 0.6f
        const val QUIET = 0.3f
        const val CHANGES = 4
    }
}

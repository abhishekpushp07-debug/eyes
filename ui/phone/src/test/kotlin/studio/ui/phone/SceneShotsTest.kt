package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.ui.phone.scene.SceneBackdrop
import studio.ui.phone.scene.SceneText
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.scene.sceneLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SceneShotsTest {
    @Test
    fun doesNotExposeTheNextBeatBeforeDelivery() {
        val initial = SceneUi(PlaceId("hall"), "Hall", StoryClock(DAWN), persistentListOf("One"), persistentListOf())
        val state = mutableStateOf(initial)
        val text = SceneText(TextStyle.Default, TextStyle.Default, "Continue")
        withShell({
            sceneLayer(state.value, text, SceneBackdrop {}, {}) { BasicText(it.value) }
        }) { view ->
            assertEquals(listOf("Hall", "06:00", "One"), view.shellText())
            state.value =
                initial.copy(beats = persistentListOf("One", "Two", "Three"), pins = persistentListOf(PinId("A")))
            view.settleShell()
            assertTrue(view.shellText().containsAll(listOf("One", "Two", "Three", "A")))
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun anAbsentHeadingTakesUpNoSpaceAboveTheFirstBeat() {
        val scene = SceneUi(PlaceId("outside"), null, null, persistentListOf("One"), persistentListOf())
        val text = SceneText(TextStyle.Default, TextStyle.Default, "Continue")
        withShell({ sceneLayer(scene, text, SceneBackdrop {}, {}) {} }) { view ->
            assertEquals(listOf("One"), view.shellText())
            val beat =
                view.shellNodes(unmerged = true).single { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "One"
                }
            assertEquals(BEAT_TOP, beat.boundsInRoot.top)
        }
    }

    private companion object {
        const val DAWN = 360
        const val BEAT_TOP = 28f
    }
}

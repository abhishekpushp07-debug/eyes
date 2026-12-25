package studio.app.debug

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.app.StudioApp
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class CueAuditionTest {
    @Test
    fun opensWithControlsAndDoesNotPlayUntilRequested() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val labels = mutableSetOf<String>()
            controller.get().setContent {
                StudioTheme {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalTextLayoutAudit provides { layout -> labels.add(layout.layoutInput.text.text) },
                    ) {
                        CueAudition({ error("No automatic playback") }) {}
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue("Sounds and touch" in labels)
            assertTrue("Select a sample" in labels)
        }
    }
}

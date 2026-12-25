package studio.ui.kit

import android.content.pm.ApplicationInfo
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Pressable
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal object ContrastCheck {
    private const val OFFSET = 0.05f
    private const val MINIMUM = 4.5f

    fun readable(
        foreground: Color,
        background: Color,
    ): Boolean {
        val a = foreground.luminance()
        val b = background.luminance()
        return (maxOf(a, b) + OFFSET) / (minOf(a, b) + OFFSET) >= MINIMUM
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SemanticsTest {
    @Test
    fun reportsOnlyTheUnlabelledIconAndExposesAnAction() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val info = activity.applicationInfo
            val saved = info.flags
            try {
                info.flags = saved or ApplicationInfo.FLAG_DEBUGGABLE
                verifyContent(activity)
            } finally {
                info.flags = saved
            }
        }
    }

    private fun verifyContent(activity: ComponentActivity) {
        val view = ComposeView(activity)
        activity.setContentView(view)
        lateinit var root: RootForTest
        var attached = false
        view.setContent {
            val host = LocalView.current
            SideEffect { root = host as RootForTest }
            StudioTheme {
                Column {
                    UnlabelledControl()
                    Pressable({}, Modifier.say("Back")) { Box(Modifier.size(ICON.dp)) }
                    Pressable({}, Modifier.action(ACTION) { attached = true }) { BasicText("Notes") }
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val errors = ShadowLog.getLogsForTag("StudioA11y").filter { "Pressable" in it.msg }
        assertEquals(ONE, errors.size)
        assertTrue("UnlabelledControl" in errors.single().msg)
        val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        val actions = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        assertTrue(actions.single { it.label == ACTION }.action())
        assertTrue(attached)
        assertTrue(ContrastCheck.readable(Color.White, Color.Black))
    }

    @Composable
    private fun UnlabelledControl() {
        Pressable({}) { Box(Modifier.size(ICON.dp)) }
    }

    private companion object {
        const val ICON = 24
        const val ONE = 1
        const val ACTION = "Attach evidence"
    }
}

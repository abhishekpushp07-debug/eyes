package studio.ui.phone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PromptStyle
import studio.ui.phone.shell.SurfaceLayer
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.SurfaceResult
import studio.ui.phone.shell.SystemPrompt
import studio.ui.phone.shell.systemPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Exercise a long permission message and an authored three-way choice.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SystemPromptsShotsTest {
    @Test
    fun theLastActionKeepsItsOriginalIndexAndClosesTheOverlay() {
        val style = PromptStyle(Color.White, TextStyle.Default, TextStyle.Default, TextStyle.Default)
        for (labels in listOf(listOf("Allow", "Cancel"), listOf("A", "B", "C"))) {
            val prompt = SystemPrompt("Service", "Description ".repeat(50), labels)
            val request = SurfaceRequest("question", prompt, SurfaceStyle.Full, required = true, canPin = false)
            var state = PhoneUiState<String>(locked = false)
            var choice: SurfaceResult<String>? = null
            val surface =
                SurfaceLayer<String, SystemPrompt>(
                    request,
                    labels.size,
                    { state.overlay },
                    { state = PhoneReducer.reduce(state, it) },
                    {
                        choice = it
                        true
                    },
                )
            surface.present()
            assertEquals(Overlay("question", required = true, coversContext = true), state.modal?.copy(owner = null))
            assertNotNull(state.modal?.owner)
            withShell({ systemPrompt(prompt, style, {}, surface::choose) }) { view ->
                val actions = view.shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                assertEquals(labels.size, actions.size)
                assertTrue(actions.last().invoke())
                assertEquals(SurfaceResult.Choose(labels.lastIndex), choice)
                assertNull(state.overlay)
            }
        }
    }
}

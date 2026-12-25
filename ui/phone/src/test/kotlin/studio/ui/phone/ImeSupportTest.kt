package studio.ui.phone

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.ui.phone.shell.configureSearchInput
import studio.ui.phone.shell.searchInsets
import studio.ui.phone.shell.storyFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// Explicit pixel insets model the keyboard during its entrance.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ImeSupportTest {
    @Test
    fun searchDisablesLearningAndSuggestions() {
        val field = EditText(RuntimeEnvironment.getApplication())
        configureSearchInput(field)
        assertTrue(field.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
        assertTrue(field.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        assertEquals(EditorInfo.IME_ACTION_SEARCH, field.imeOptions and EditorInfo.IME_MASK_ACTION)
    }

    @Test
    fun fieldsInThePhoneKeepTheirKeyboardActionsWithoutLearningFromStoryText() {
        val inputs =
            listOf(
                KeyboardType.Text to InputType.TYPE_CLASS_TEXT,
                KeyboardType.Number to InputType.TYPE_CLASS_NUMBER,
            )
        for ((keyboard, inputClass) in inputs) {
            withShellActivity({
                storyFrame({}) {
                    BasicTextField(
                        state = rememberTextFieldState(),
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = keyboard,
                                autoCorrectEnabled = true,
                                imeAction = ImeAction.Done,
                            ),
                    )
                }
            }) { activity, view ->
                activity.windowFocusChanged(true)
                view.settleShell()
                val field = view.shellNodes().single { it.config.contains(SemanticsActions.SetText) }
                val activate = assertNotNull(field.config.getOrNull(SemanticsActions.OnClick)?.action)
                assertTrue(activate())
                view.settleShell()
                val editor = EditorInfo()
                assertNotNull(view.getChildAt(0).onCreateInputConnection(editor))
                assertTrue(editor.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
                assertEquals(EditorInfo.IME_ACTION_DONE, editor.imeOptions and EditorInfo.IME_MASK_ACTION)
                assertEquals(inputClass, editor.inputType and InputType.TYPE_MASK_CLASS)
                if (keyboard == KeyboardType.Text) {
                    assertTrue(editor.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
                    assertEquals(0, editor.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
                }
            }
        }
    }

    @Test
    fun preservesSpaceAboveEachInsetAndExcludesGhost() {
        val inset = mutableIntStateOf(0)
        var available = 0
        var hideGhost = false
        withShell({
            searchInsets(WindowInsets(bottom = inset.intValue)) { modifier, shown ->
                hideGhost = shown
                Box(modifier.fillMaxSize()) { Box(Modifier.fillMaxSize().onSizeChanged { available = it.height }) }
            }
        }) { view ->
            for (height in listOf(64, 170, 300, 0)) {
                inset.intValue = height
                view.settleShell()
                view.shellNodes()
                assertEquals(view.height - height, available)
                assertEquals(height > 0, hideGhost)
            }
        }
    }
}

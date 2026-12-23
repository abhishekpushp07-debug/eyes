package studio.ui.phone

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.ui.phone.shell.configureSearchInput
import studio.ui.phone.shell.searchInsets
import kotlin.test.Test
import kotlin.test.assertEquals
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

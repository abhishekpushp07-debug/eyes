package studio.ui.phone.shell

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

private const val NO_INSET = 0

/** Apply on field creation so a search never inherits the conversation's input policy. */
public fun configureSearchInput(field: EditText) {
    field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    field.imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    field.setSingleLine()
}

@Composable
internal fun searchInsets(
    insets: WindowInsets = WindowInsets.ime,
    content: @Composable (Modifier, Boolean) -> Unit,
) {
    val shown = insets.getBottom(LocalDensity.current) > NO_INSET
    val keyboard by rememberUpdatedState(LocalSoftwareKeyboardController.current)
    val focus = LocalFocusManager.current
    BackHandler(enabled = shown) {
        keyboard?.hide()
        focus.clearFocus()
    }
    content(Modifier.windowInsetsPadding(insets), shown)
}

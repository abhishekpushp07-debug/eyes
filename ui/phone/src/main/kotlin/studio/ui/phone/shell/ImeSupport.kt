package studio.ui.phone.shell

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

private const val NO_INSET = 0
internal val LocalSearchKeyboard = compositionLocalOf { false }

/** Apply at the phone window so search, notebook drafts and other plugin fields all share the policy. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun privatePhoneInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(
                PlatformTextInputMethodRequest { editor ->
                    request.createInputConnection(editor).also {
                        editor.imeOptions = editor.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                        if ((editor.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT) {
                            val text = editor.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT.inv()
                            editor.inputType = text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        }
                    }
                },
            )
        },
        content = content,
    )
}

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
    val density = LocalDensity.current
    val shown by remember(insets, density) { derivedStateOf { insets.getBottom(density) > NO_INSET } }
    val keyboard by rememberUpdatedState(LocalSoftwareKeyboardController.current)
    val focus = LocalFocusManager.current
    CompositionLocalProvider(LocalSearchKeyboard provides shown) {
        content(Modifier.windowInsetsPadding(insets), shown)
    }
    // This handler runs before a route's own Back action while a real keyboard is visible.
    BackHandler(enabled = shown) {
        keyboard?.hide()
        focus.clearFocus()
    }
}

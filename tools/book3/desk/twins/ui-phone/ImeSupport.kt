package studio.ui.phone.shell

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** The desk has no Android keyboard: the same names, without its input connection. */
internal val LocalSearchKeyboard = compositionLocalOf { false }

@Composable
internal fun privatePhoneInput(content: @Composable () -> Unit): Unit = content()

public fun configureSearchInput(field: EditText) {
    field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    field.imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    field.setSingleLine()
}

@Composable
internal fun searchInsets(
    insets: WindowInsets = WindowInsets.ime,
    content: @Composable (Modifier, Boolean) -> Unit,
): Unit = content(Modifier, false)

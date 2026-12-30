package studio.surfaces.search

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget

/** The field and the key of the keyboard, which hands in a word when the question wants one. */
@Composable
internal fun SearchInput(
    input: TextFieldState,
    words: Lexicon,
    minimize: () -> Unit,
    handIn: (() -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(input) { focus.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Search, null, Modifier.padding(Studio.dimens.space12))
        BasicTextField(
            state = input,
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            onKeyboardAction = { if (handIn != null) handIn() else manager.clearFocus() },
            modifier =
                Modifier
                    .weight(WHOLE)
                    .minimumTouchTarget()
                    .testTag("search.field")
                    .focusRequester(focus)
                    .semantics { contentDescription = words.text(LexKeys.SEARCH_LABEL) },
            decorator = { field ->
                if (input.text.isEmpty()) Text(words.text(LexKeys.SEARCH_LABEL), color = Studio.colors.onSurfaceMedium)
                field()
            },
        )
        QuietButton(words.text(LexKeys.SEARCH_MINIMIZE), minimize)
    }
}

private const val WHOLE = 1f

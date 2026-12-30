package studio.surfaces.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.shell.PageBackHandler

/** A numeric keyboard can send 715 or 0715. Hardware keyboards can also send 07:15 or 07.15. */
@Composable
internal fun MinutePicker(
    label: String,
    window: TimeSearch<StoryDate>,
    handle: Handle,
    cancel: () -> Unit,
    pick: (Int) -> Unit,
) {
    val minute = window.minute(handle)
    val limits = remember(window, handle) { window.limits(handle) }
    val focus = remember { FocusRequester() }
    val input =
        remember(label, minute) {
            val time = StoryClock(minute).format()
            TextFieldState(time, TextRange(FIRST_MINUTE, time.length))
        }
    // IME Done can arrive in the same frame as the final keystroke.
    val commit: () -> Unit = { input.minuteIn(limits)?.let(pick) }
    val words = Studio.lexicon
    LaunchedEffect(input) { focus.requestFocus() }
    PageBackHandler(cancel)
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Studio.dimens.space8),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.padding(end = Studio.dimens.space8), style = Studio.type.label)
            BasicTextField(
                state = input,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                onKeyboardAction = { commit() },
                modifier =
                    Modifier
                        .focusRequester(focus)
                        .width(ENTRY_WIDTH.dp)
                        .minimumTouchTarget()
                        .background(Studio.colors.surface1, Studio.shapes.card)
                        .padding(Studio.dimens.space8)
                        .semantics { contentDescription = label },
            )
        }
        Row {
            QuietButton(words.text(LexKeys.CHAT_BACK), cancel)
            QuietButton(words.text(LexKeys.DECISION_CONFIRM), commit, enabled = input.minuteIn(limits) != null)
        }
    }
}

private fun TextFieldState.minuteIn(limits: IntRange): Int? = text.toString().minuteOrNull()?.takeIf { it in limits }

private fun String.minuteOrNull(): Int? {
    val value =
        if (length in SHORT_TIME..FULL_TIME && all(Char::isDigit)) {
            dropLast(MINUTE_DIGITS) + ":" + takeLast(MINUTE_DIGITS)
        } else {
            this
        }
    return StoryClock.parse(value).getOrNull()?.minuteOfDay
}

private const val ENTRY_WIDTH = 100
private const val SHORT_TIME = 3
private const val FULL_TIME = 4
private const val MINUTE_DIGITS = 2

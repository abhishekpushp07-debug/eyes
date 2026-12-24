package studio.apps.ledger.page

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pointer cancellation aborts the hold. The accessibility long-click action uses the same one-shot controller. */
@Composable
internal fun renderSignControl(
    controller: CommitPage,
    label: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    if (!controller.canSign) return
    val scope = rememberCoroutineScope()
    DisposableEffect(controller) { onDispose(controller::cancel) }
    val action =
        modifier
            .heightIn(min = HEIGHT.dp)
            .pointerInput(controller) {
                detectTapGestures(
                    onPress = {
                        val timer = scope.launch { hold(controller) }
                        try {
                            tryAwaitRelease()
                        } finally {
                            timer.cancel()
                            controller.cancel()
                        }
                    },
                )
            }.semantics {
                role = Role.Button
                onLongClick(label) {
                    scope.launch { hold(controller) }
                    true
                }
            }
    BasicText(label, modifier = action.padding(PAD.dp), style = style)
}

private suspend fun hold(controller: CommitPage) {
    controller.press(SystemClock.uptimeMillis())
    delay(CommitPage.HOLD_MS)
    controller.advance(SystemClock.uptimeMillis())
}

private const val HEIGHT = 48
private const val PAD = 12

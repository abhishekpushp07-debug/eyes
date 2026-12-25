package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay

private const val START = 0
private const val REST_MS = 500L

/** A question that comes by itself takes no touch until the finger that was tapping on has rested. */
@Composable
internal fun Modifier.afterTapping(): Modifier {
    var waiting by remember { mutableStateOf(true) }
    var taps by remember { mutableIntStateOf(START) }
    LaunchedEffect(taps) {
        delay(REST_MS)
        waiting = false
    }
    if (!waiting) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) taps++
                event.changes.forEach { it.consume() }
            }
        }
    }
}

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
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val START = 0
private const val REST_MS = 500L
private const val LONGEST_MS = 2_000L

/** A question that comes by itself takes no touch until the finger that was tapping on has rested. */
@Composable
internal fun Modifier.afterTapping(): Modifier {
    var waiting by remember { mutableStateOf(true) }
    val touches = remember { mutableIntStateOf(START) }
    LaunchedEffect(Unit) {
        withTimeoutOrNull(LONGEST_MS) {
            do {
                val before = touches.intValue
                delay(REST_MS)
            } while (touches.intValue != before)
        }
        waiting = false
    }
    if (!waiting) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                touches.intValue++
            }
        }
    }
}

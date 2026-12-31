package studio.ui.phone.lock

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.ui.phone.clock.needsTime

/** Shorter than any last line stays, so that it cannot run out between two of them. */
private const val MOMENT_MS = 500L

/** The evening is over and its last lines are still to be read. A list shows them by itself, and no press answers any more. */
public val LocalLastLines: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/**
 * The page stays where it is and goes on: its last row still arrives, the list goes to it, a finger moves it and a screen
 * reader hears it. Moved into another place it would lose the way to its last row.
 */
@Composable
internal fun lastLines(
    session: TitleSession,
    on: Boolean,
    page: @Composable () -> Unit,
) {
    val slowly = needsTime()
    val readOn = { session.intent(Intent.ReadOn(slowly)) }
    if (on && slowly) LaunchedEffect(session) { readOn() }
    val held = if (on) Modifier.onPreviewKeyEvent { true }.onlyStrokes(readOn) else Modifier
    CompositionLocalProvider(LocalLastLines provides on) {
        Box(Modifier.fillMaxSize().then(held), propagateMinConstraints = true) { page() }
    }
}

/**
 * A press begins with a touch that nobody else has taken. A stroke does not ask for that, so only strokes are left. The
 * evening does not end under a finger: [readOn] is called when it comes, when it goes and every moment that it stays.
 */
@Composable
private fun Modifier.onlyStrokes(readOn: () -> Unit): Modifier {
    val latest by rememberUpdatedState(readOn)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            var resting = false
            while (true) {
                val event =
                    if (resting) {
                        withTimeoutOrNull(MOMENT_MS) { awaitPointerEvent(PointerEventPass.Initial) }
                    } else {
                        awaitPointerEvent(PointerEventPass.Initial)
                    }
                event?.changes?.forEach { if (it.changedToDown()) it.consume() }
                if (event != null) resting = event.changes.any { it.pressed }
                latest()
            }
        }
    }
}

/** The way to the newest line is the one press that still answers, for it leads nowhere else. */
@Composable
public fun Modifier.answersToTheLast(press: () -> Unit): Modifier {
    val latest by rememberUpdatedState(press)
    if (!LocalLastLines.current) return this
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            if (waitForUpOrCancellation() != null) latest()
        }
    }
}

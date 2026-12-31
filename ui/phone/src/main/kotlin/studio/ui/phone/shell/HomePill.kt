package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.phone.examine.LocalShutPhone
import studio.ui.phone.lock.LocalLastLines

private const val TOUCH_DP = 48
private const val PILL_WIDTH_DP = 96
private const val PILL_HEIGHT_DP = 4
private const val DOT_OFFSET_DP = -11
private const val DOT_DP = 6

@Composable
internal fun homePill(
    label: String,
    color: Color,
    waiting: String? = null,
    home: () -> Unit,
) {
    if (LocalShutPhone.current != null) return
    val inset = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(inset)
            .height(TOUCH_DP.dp)
            .semantics {
                contentDescription = label
                if (waiting != null) stateDescription = waiting
            }.clickable(onClickLabel = label, onClick = home)
            .then(if (LocalLastLines.current) Modifier else Modifier.pulled(home)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(PILL_WIDTH_DP.dp, PILL_HEIGHT_DP.dp).background(color, CircleShape))
        if (waiting != null) {
            Box(Modifier.offset(y = DOT_OFFSET_DP.dp).size(DOT_DP.dp).background(Studio.colors.accent, CircleShape))
        }
    }
}

/** The stroke upwards. While the last lines of an evening are to be read there is no way back to them, so there it does not lead away. */
private fun Modifier.pulled(home: () -> Unit): Modifier =
    pointerInput(home) {
        var movement = Offset.Zero
        detectDragGestures(
            onDragStart = { movement = Offset.Zero },
            onDragEnd = { if (homeGesture(movement.x, movement.y, viewConfiguration.touchSlop) != null) home() },
        ) { change, amount ->
            change.consume()
            movement += amount
        }
    }

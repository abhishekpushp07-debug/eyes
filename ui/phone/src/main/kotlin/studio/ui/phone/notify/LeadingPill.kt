package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp

private const val FILL = 1f
private const val PEAK = 1.04f
private const val HALF_PULSE_MS = 140
private const val GAP = 8
private const val INSET = 12
private const val MINIMUM_TARGET = 48

@Composable
internal fun <C : Any> leadingPill(
    state: Leading<C>,
    style: NoticeStyle<C>,
    text: String,
    reducedMotion: Boolean,
    open: (C) -> Unit,
) {
    val row = state.pill ?: return
    val scale = remember { Animatable(FILL) }
    LaunchedEffect(state.lastNudge, row.seq, reducedMotion) {
        scale.snapTo(FILL)
        if (state.pulse && !reducedMotion) {
            scale.animateTo(PEAK, tween(HALF_PULSE_MS))
            scale.animateTo(FILL, tween(HALF_PULSE_MS))
        }
    }
    val pill =
        Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.defaultMinSize(minHeight = MINIMUM_TARGET.dp)
            .background(style.palette.surface, CircleShape)
            .clickable(role = Role.Button) { open(row.context) }
            .clearAndSetSemantics {
                contentDescription = style.description(row)
                role = Role.Button
                onClick {
                    open(row.context)
                    true
                }
            }.padding(horizontal = INSET.dp)
    Row(pill, Arrangement.spacedBy(GAP.dp), Alignment.CenterVertically) {
        style.icon(row)
        BasicText(text, style = style.palette.title)
    }
}

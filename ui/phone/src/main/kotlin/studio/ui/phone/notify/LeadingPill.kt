package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.ui.kit.Studio
import studio.ui.phone.shell.ResumeAccess

private const val FILL = 1f
private const val PEAK = 1.04f
private const val GAP = 8
private const val INSET = 12
private const val MINIMUM_TARGET = 48
private const val PENCIL_DP = 24

@Composable
internal fun mountedLeadingPill(
    state: Leading<NoticeTarget>,
    style: NoticeStyle<NoticeTarget>,
    label: AlertLabel,
    reducedMotion: Boolean,
    open: (NoticeTarget) -> Unit,
) {
    val row = state.pill ?: return
    val pill = NoticeStyle(style.palette, style.icon, label.description)
    leadingPill(state, pill, if (row.yourTurn) label.turn else label.text, reducedMotion, open)
}

@Composable
internal fun <C : Any> leadingPill(
    state: Leading<C>,
    style: NoticeStyle<C>,
    text: String,
    reducedMotion: Boolean,
    open: (C) -> Unit,
) {
    val row = state.pill ?: return
    val spec = Studio.motion.pillIn.spec
    val scale = remember { Animatable(FILL) }
    LaunchedEffect(state.lastNudge, row.seq, reducedMotion) {
        scale.snapTo(FILL)
        if (state.pulse && !reducedMotion) {
            scale.animateTo(PEAK, spec)
            scale.animateTo(FILL, spec)
        }
    }
    val owner = LocalLifecycleOwner.current
    val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
    val canTap = rememberTapGuard(row.seq, floating = true)

    fun activate(): Boolean {
        if (!resumed() || !canTap()) return false
        open(row.context)
        return true
    }
    val pill =
        Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.defaultMinSize(minHeight = MINIMUM_TARGET.dp)
            .background(style.palette.surface, CircleShape)
            .clearAndSetSemantics {
                contentDescription = style.description(row)
                role = Role.Button
                onClick(action = ::activate)
            }.clickable(role = Role.Button) { activate() }
            .padding(horizontal = INSET.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space2), contentAlignment = Alignment.Center) {
        Row(pill, Arrangement.spacedBy(GAP.dp), Alignment.CenterVertically) {
            if (row.yourTurn) pencil(Modifier.size(PENCIL_DP.dp)) else style.icon(row)
            BasicText(text, style = style.palette.title)
        }
    }
}

@Composable
@Suppress("MagicNumber") // Optical coordinates on the 24 dp icon grid.
private fun pencil(modifier: Modifier) {
    val ink = Studio.colors.onSurfaceHigh
    Canvas(modifier) {
        val unit = size.width / PENCIL_DP
        val outline =
            Path().apply {
                moveTo(4 * unit, 20 * unit)
                lineTo(5 * unit, 15 * unit)
                lineTo(17 * unit, 3 * unit)
                lineTo(21 * unit, 7 * unit)
                lineTo(9 * unit, 19 * unit)
                close()
                moveTo(14 * unit, 6 * unit)
                lineTo(18 * unit, 10 * unit)
            }
        drawPath(outline, ink, style = Stroke(width = 1.8f * unit))
    }
}

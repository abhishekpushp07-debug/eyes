package studio.apps.evidence.drop

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget

/** Keep the hit target at the edge even when only the narrow tab is drawn. */
@Composable
internal fun BoxScope.DockTab(
    state: DockBehaviour?,
    open: () -> Unit,
    modifier: Modifier = Modifier,
    announcement: String? = null,
) {
    if (state == null) return
    val anchor = if (state.side == DockSide.Left) Alignment.CenterStart else Alignment.CenterEnd
    val spoken = Studio.lexicon.text(LexKeys.EVIDENCE_PICKER_COUNT, "count" to state.count.toString())
    val pulse = grantPulse(state)
    Box(
        modifier
            .align(anchor)
            .minimumTouchTarget()
            .clickable(role = Role.Button, onClick = open)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (announcement != null) {
                    liveRegion = LiveRegionMode.Polite
                    stateDescription = announcement
                }
            },
        contentAlignment = anchor,
    ) {
        val shape = Studio.shapes.card
        val face =
            Modifier
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }.background(Studio.colors.pin, shape)
        if (state.tucked) {
            Box(face.width(Studio.dimens.space8).height(Studio.dimens.minTouchTarget))
        } else {
            val ink = if (Studio.dark) Studio.colors.onPaper else Studio.colors.onAccent
            Column(
                face.padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.PinFilled, null, Modifier.size(Studio.dimens.space16), ink)
                Text(state.count.toString(), style = Studio.type.label, color = ink)
            }
        }
    }
}

@Composable
private fun grantPulse(state: DockBehaviour): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val pulse = remember { Animatable(REST) }
    var previous by remember { mutableIntStateOf(state.count) }
    val spec = Studio.motion.press.spec
    val animate = !Studio.reduceMotion
    LaunchedEffect(state.count, animate) {
        val grant = state.count > previous
        previous = state.count
        pulse.snapTo(if (grant && animate) EMPHASIS else REST)
        if (grant && animate) pulse.animateTo(REST, spec)
    }
    return pulse
}

private const val REST = 1f
private const val EMPHASIS = 1.12f

/** The phone host selects visibility for Home and app layers and tucks the tab beside the keyboard or viewer. */
@Composable
public fun BoxScope.EvidenceDockTab(
    count: Int,
    visible: Boolean,
    open: () -> Unit,
    left: Boolean = false,
    tucked: Boolean = false,
) {
    if (!visible) return
    val side = if (left) DockSide.Left else DockSide.Right
    DockTab(DockBehaviour(side, tucked, count), open)
}

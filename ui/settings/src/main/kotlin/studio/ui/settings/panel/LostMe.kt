package studio.ui.settings.panel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.panel.LostWhy
import studio.panel.PanelLine
import studio.script.model.words.P57Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/**
 * A small open ring in the status bar that belongs to no app of the story. A tap closes it, and for six seconds four
 * reasons lie under it. It stays closed as long as he stands at a line where he was [lost], also after the app was ended,
 * so that he sees that it is noted. A new tap is noted when it lies on the disk, which is when its line is [held], and not
 * before. While the disk is full nothing is [kept], and then neither the ring nor the reasons say so. Lay it over the phone as a sibling, at the top edge of the phone: nothing below it
 * reads its state, only the ring and the reasons take a touch, and the story goes on.
 */
@Composable
public fun LostMe(
    state: LostMeState,
    modifier: Modifier = Modifier,
    lost: Boolean = false,
    kept: Boolean = true,
    held: PanelLine? = state.report?.at,
) {
    val report = state.report
    val words = Studio.lexicon
    val stay = LocalAccessibilityManager.current.stay()
    LaunchedEffect(report) {
        if (report == null) return@LaunchedEffect
        state.settleAfter(stay)
    }
    DisposableEffect(state) { onDispose(state::settle) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val lies = report != null && report.at == held
        ring(state, noted = kept && (lost || lies))
        val fade = Studio.motion.pillIn.spec
        val asks = report != null && report.why == null && (lies || !kept)
        AnimatedVisibility(asks, enter = fadeIn(fade), exit = fadeOut(fade)) {
            reasons(state, words.text(if (kept) P57Words.LOST_ASK else P57Words.LOST_FULL))
        }
    }
}

/** Somebody who set his phone to give him more time for buttons gets it here too. */
private fun AccessibilityManager?.stay(): Long =
    this?.calculateRecommendedTimeoutMillis(LOST_STAY_MS, containsText = true, containsControls = true) ?: LOST_STAY_MS

@Composable
private fun ring(
    state: LostMeState,
    noted: Boolean,
) {
    val words = Studio.lexicon
    val ink = Studio.colors.onSurfaceHigh
    // On the pages of the phone nobody sees this ground. Over a call or a photograph the ring would be lost without it.
    val ground = Studio.colors.surface0.copy(alpha = GROUND)
    val report = state.report
    val said = words.text(if (noted) P57Words.LOST_NOTED else P57Words.LOST_READY)
    val offered = if (report == null) emptyList() else LostWhy.entries
    val reasons = offered.map { reasonAction(words.text(PanelKeys.of(it)), it, state) }
    val player = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val closed = animateFloatAsState(if (noted) CLOSED else OPEN, Studio.motion.pillIn.spec)
    Pressable(
        onClick = {
            player?.invoke(tick)
            state.tap()
        },
        modifier =
            Modifier.semantics {
                stateDescription = said
                customActions = reasons
            },
        description = words.text(P57Words.LOST_NAME),
    ) {
        // It stands in the line of the clock, and its target reaches a little below the bar.
        val clock = Studio.type.meta.lineHeight
        val edge = Studio.dimens.space4
        val face =
            Modifier.drawBehind {
                val middle = center.copy(y = edge.toPx() + clock.toPx() * HALF)
                drawCircle(ground, middle.y, middle)
                ring(closed.value, ink, middle)
            }
        Box(face.size(Studio.dimens.minTouchTarget))
    }
}

/** A screen reader reaches the reasons from the ring itself and need not look for them on the screen. */
private fun reasonAction(
    label: String,
    why: LostWhy,
    state: LostMeState,
): CustomAccessibilityAction =
    CustomAccessibilityAction(label) {
        state.because(why)
        true
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun reasons(
    state: LostMeState,
    head: String,
) {
    val words = Studio.lexicon
    val d = Studio.dimens
    val colors = Studio.colors
    val shape = Studio.shapes.card
    Column(
        Modifier
            .padding(horizontal = d.space12)
            .widthIn(max = WIDEST.dp)
            .fillMaxWidth()
            .border(d.outline, colors.outline, shape)
            .background(colors.surface2, shape)
            // A finger that misses a reason must not press what lies behind the card.
            .pointerInput(Unit) {}
            .padding(start = d.space12, end = d.space8, bottom = d.space4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val asked = Modifier.weight(FILL).liveRegion(polite = true)
            Text(head, asked, Studio.type.label)
            QuietButton(words.text(P57Words.LOST_UNDO), state::undo)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(d.space8)) {
            for (why in LostWhy.entries) reason(words.text(PanelKeys.of(why))) { state.because(why) }
        }
    }
}

@Composable
private fun reason(
    label: String,
    onClick: () -> Unit,
) {
    val d = Studio.dimens
    Pressable(onClick) {
        val face = Modifier.border(d.outline, Studio.colors.outline, Studio.shapes.pill)
        Text(label, face.padding(horizontal = d.space12, vertical = d.space8), Studio.type.bodySmall)
    }
}

/** Six seconds, the time to read four short lines twice. */
internal const val LOST_STAY_MS = 6_000L
private const val HALF = 0.5f
private const val GROUND = 0.75f
private const val FILL = 1f

package studio.ui.phone.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.ui.kit.components.Avatar
import studio.ui.phone.notify.LocalNoticeIcons
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeLayout
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.noticeCard

private const val INSET = 20
private const val MINIMUM_TARGET = 48
private const val AVATAR = 36
private const val SINGLE = 1

/** Measure the real wrapped label so its arrival cannot move the notice. Leave it unplaced and silent. */
private val reservedAction =
    Modifier.clearAndSetSemantics {}.layout { measurable, constraints ->
        val label = measurable.measure(constraints)
        layout(label.width, label.height) {}
    }

@Composable
internal fun <C : Any> endingSurface(
    state: EpisodeEnding<C>,
    style: LockStyle<C>,
    continueLabel: String,
    content: @Composable () -> Unit,
    onContinue: () -> Unit,
) {
    val inside = Modifier.fillMaxSize().background(Color.Black)
    Box(inside, contentAlignment = Alignment.BottomCenter) {
        when (state.stage) {
            EndingStage.READING, EndingStage.SLEEP -> {
                content()
            }

            EndingStage.BLACK, EndingStage.FINISHED -> {
                // The parent holds the black frame.
            }

            EndingStage.WAKE, EndingStage.HELD, EndingStage.CONTINUE -> {
                style.wallpaper()
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = LOCK_DIM)))
                endingPage(state, style, continueLabel, onContinue)
            }
        }
        if (state.stage != EndingStage.CONTINUE && state.stage != EndingStage.READING) blockEndingTouches()
    }
}

@Composable
private fun <C : Any> endingPage(
    state: EpisodeEnding<C>,
    style: LockStyle<C>,
    continueLabel: String,
    onContinue: () -> Unit,
) {
    val ready = state.stage == EndingStage.CONTINUE
    val page =
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(), enabled = ready)
            .padding(INSET.dp)
    Column(page, Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            state.lock.minute?.let {
                BasicText(it.clock.format(), Modifier.padding(top = (LOCK_TOP - INSET).dp), style = style.heading.clock)
                BasicText(it.date.format(), Modifier.padding(bottom = INSET.dp), style = style.heading.date)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            state.row?.let { row ->
                val layout = if (state.lock.contact == null) NoticeLayout.ENDING else NoticeLayout.ENDING_WITH_AVATAR
                val card =
                    NoticeStyle<C>(style.card.palette.copy(layout = layout), {
                        if (state.lock.contact == null) style.card.icon(row) else endingAvatar(state.lock)
                    }) { "${it.sender}, ${it.preview}" }
                noticeCard(NoticeGroup(row, SINGLE), card, announce = true, onTap = null)
            }
            val action =
                if (ready) {
                    Modifier
                        .clickable(role = Role.Button, onClick = onContinue)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                } else {
                    reservedAction
                }
            BasicText(
                continueLabel,
                Modifier.defaultMinSize(minHeight = MINIMUM_TARGET.dp).then(action).padding(INSET.dp),
                style = style.heading.date,
            )
        }
    }
}

@Composable
private fun endingAvatar(lock: EndingLock) {
    val contact = lock.contact ?: return
    Avatar(contact, AVATAR.dp) {
        lock.photo?.let { photo ->
            val px = with(LocalDensity.current) { AVATAR.dp.roundToPx() }
            LocalNoticeIcons.current?.Image(photo, IntSize(px, px), Modifier.fillMaxSize(), null)
        }
    }
}

@Composable
internal fun blockEndingTouches() {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
        },
    )
}

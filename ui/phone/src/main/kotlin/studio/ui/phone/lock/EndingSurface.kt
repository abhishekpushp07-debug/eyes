package studio.ui.phone.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.noticeCard

private const val INSET = 20
private const val MINIMUM_TARGET = 48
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
                Column(Modifier.padding(INSET.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    state.row?.let { row ->
                        val card = NoticeStyle(style.card.palette, style.card.icon) { "${it.sender}, ${it.preview}" }
                        noticeCard(NoticeGroup(row, SINGLE), card, announce = true, onTap = null)
                    }
                    val action =
                        if (state.stage == EndingStage.CONTINUE) {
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
        if (state.stage != EndingStage.CONTINUE && state.stage != EndingStage.READING) blockEndingTouches()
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

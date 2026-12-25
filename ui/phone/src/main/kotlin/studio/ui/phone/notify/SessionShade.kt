package studio.ui.phone.notify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import studio.engine.world.Ctx
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.shadeLayer
import studio.ui.phone.shell.shadePanel

@Stable
internal class ShadePresentation(
    val date: String,
    val empty: String,
    val background: Color,
    val text: TextStyle,
    val card: NoticeStyle<NoticeTarget>,
)

/** Share the lock's publication. The pull layer owns the only click action on each card. */
@Composable
@Suppress("LongParameterList") // The live status and page are separate composable slots.
internal fun sessionShade(
    notices: SessionNotices,
    pull: ShadePull,
    style: ShadePresentation,
    open: (Ctx) -> Unit,
    status: @Composable () -> Unit = {},
    page: @Composable () -> Unit,
) {
    shadeLayer(pull, page) { fraction ->
        val frame by notices.state.collectAsState()
        val playback = remember(pull) { frame.playback }
        if (frame.playback != playback || frame.recap != null) {
            LaunchedEffect(pull) { pull.dismiss() }
        } else {
            noticeShade(style, { frame.shade }, fraction, status) { row ->
                if (notices.state.value.shade
                        .any { row in it }
                ) {
                    notices.tap(playback, row.context, open)
                }
            }
        }
    }
}

@Composable
internal fun noticeShade(
    style: ShadePresentation,
    readGroups: () -> List<List<Arrival<NoticeTarget>>>,
    fraction: () -> Float,
    status: @Composable () -> Unit,
    open: (Arrival<NoticeTarget>) -> Unit,
) {
    val groups = readGroups()
    val content =
        remember(style, groups) {
            ShadeContent(style.date, style.empty, groups, style.background, style.text)
        }
    shadePanel({ content }, fraction, { it.seq }, open, status) { row ->
        noticeCard(NoticeGroup(row, SINGLE), style.card, onTap = null)
    }
}

private const val SINGLE = 1

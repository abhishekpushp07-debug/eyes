package studio.app

import androidx.compose.runtime.Composable
import studio.engine.session.SessionNotice
import studio.ui.hub.RecoveryNotice
import studio.ui.hub.RecoveryToast
import studio.ui.hub.StoryFaultScreen

@Composable
internal fun StoryProblem(
    code: String,
    retry: () -> Unit,
    leave: () -> Unit,
) {
    StoryFaultScreen(code, retry, leave)
}

@Composable
internal fun RecoveryMessage(
    notice: SessionNotice,
    shown: () -> Unit,
) {
    val message =
        when (notice) {
            SessionNotice.EPISODE_RESTARTED_BY_UPDATE -> RecoveryNotice.RESTART
            SessionNotice.RESTORED_FROM_BACKUP -> RecoveryNotice.BACKUP
        }
    RecoveryToast(message, shown)
}

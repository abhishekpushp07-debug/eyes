package studio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import studio.engine.session.SessionNotice
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.components.Toast

/** Single-title installations can still recover when the library is omitted. */
@Composable
internal fun StoryProblem(
    code: String,
    retry: () -> Unit,
    leave: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(Studio.dimens.space24),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
    ) {
        Text("This step couldn’t finish", style = Studio.type.title)
        Text("Support code $code", style = Studio.type.mono)
        PrimaryButton("Go back one step", retry)
        QuietButton("Leave this episode", leave)
    }
}

@Composable
internal fun RecoveryMessage(
    notice: SessionNotice,
    shown: () -> Unit,
) {
    val done by rememberUpdatedState(shown)
    LaunchedEffect(notice) {
        delay(READ_MS)
        done()
    }
    val message =
        when (notice) {
            SessionNotice.EPISODE_RESTARTED_BY_UPDATE -> "An update restarted this episode."
            SessionNotice.RESTORED_FROM_BACKUP -> "Your progress was restored from a backup."
        }
    Toast(message)
}

private const val READ_MS = 3_000L

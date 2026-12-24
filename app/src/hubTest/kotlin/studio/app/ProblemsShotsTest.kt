package studio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionNotice
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProblemsShotsTest {
    @Test
    fun threeFailuresOneFaultAndTwoRecoveryNotices() {
        failure("RETRY", BootResult.Failure.PackDamaged)
        failure("UPDATE", BootResult.Failure.NeedsNewerApp)
        failure("STORAGE", BootResult.Failure.Storage)
        capture("fault", SCREEN) { StoryProblem("V34-18", {}, {}) }
        capture("BACKUP", CARD) { RecoveryMessage(SessionNotice.RESTORED_FROM_BACKUP) {} }
        capture("RESTART", CARD) { RecoveryMessage(SessionNotice.EPISODE_RESTARTED_BY_UPDATE) {} }
    }

    private fun failure(
        name: String,
        cause: BootResult.Failure,
    ) {
        capture(name, CARD) { BootFailure(RootState.Hub(cause.message, MINI_ID)) {} }
    }

    private fun capture(
        name: String,
        height: Int,
        content: @Composable () -> Unit,
    ) {
        Shot.matrix("problem-$name", listOf(true), listOf(NORMAL), listOf(ShotConfig(WIDTH, height))) {
            Box(
                Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

private const val NORMAL = 1f
private const val WIDTH = 412
private const val SCREEN = 720
private const val CARD = 216

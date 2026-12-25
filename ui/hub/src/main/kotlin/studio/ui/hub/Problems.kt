package studio.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Banner
import studio.ui.kit.components.Icon
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

public enum class BootProblem(
    internal val sentence: String,
    internal val action: String,
) {
    RETRY("The story couldn’t open.", "Try again"),
    UPDATE("This story needs a newer version of the app.", "Update app"),
    STORAGE("There’s too little space to save this story.", "Free some space"),
}

public enum class RecoveryNotice(
    internal val text: String,
    internal val heading: String,
) {
    BACKUP("Your progress was restored from a backup.", "Progress restored"),
    RESTART("An update restarted this episode.", "Episode restarted"),
}

@Composable
public fun BootProblemCard(
    problem: BootProblem,
    onAction: () -> Unit,
) {
    val d = Studio.dimens
    Column(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.surface2, Studio.shapes.card)
            .padding(d.space16)
            .liveRegion(polite = true),
        verticalArrangement = Arrangement.spacedBy(d.space12),
    ) {
        Text(problem.sentence)
        PrimaryButton(problem.action, onAction)
    }
}

@Composable
public fun StoryFaultScreen(
    diagnosticId: String,
    onBackStep: () -> Unit,
    onLeave: () -> Unit,
) {
    val d = Studio.dimens
    val colors = Studio.colors
    val id = diagnosticId.takeIf { safeId.matches(it) } ?: "STORY"
    Column(
        Modifier.fillMaxSize().background(colors.surface0).padding(d.space24),
        verticalArrangement = Arrangement.spacedBy(d.space16, Alignment.CenterVertically),
    ) {
        Icon(Icons.Info, null, tint = colors.danger)
        Text("This step couldn’t finish", style = Studio.type.title)
        Text("Try the previous step again or leave this episode.", color = colors.onSurfaceMedium)
        Text("Support code $id", style = Studio.type.mono, color = colors.onSurfaceLow)
        PrimaryButton("Go back one step", onBackStep, Modifier.fillMaxWidth())
        QuietButton("Leave this episode", onLeave, Modifier.fillMaxWidth())
    }
}

@Composable
public fun RecoveryToast(
    notice: RecoveryNotice,
    onShown: () -> Unit,
) {
    val done by rememberUpdatedState(onShown)
    LaunchedEffect(notice) {
        delay(READ_MS)
        done()
    }
    Banner(
        avatar = { Icon(Icons.Info, null) },
        title = notice.heading,
        preview = notice.text,
        appLabel = "Story",
        modifier = Modifier.padding(Studio.dimens.space8).liveRegion(polite = true),
    )
}

private val safeId = Regex("[A-Za-z0-9_-]{1,16}")
private const val READ_MS = 3_000L

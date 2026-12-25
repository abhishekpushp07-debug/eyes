package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.kernel.TitleId
import studio.platform.CrashGuard
import studio.platform.CrashReport
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.resetProgressDialog
import studio.ui.kit.layout.SystemBars

/** Restrict this launch without rewriting the reader's preferences. */
internal class RenderPolicy(
    val lowQuality: Boolean,
) {
    val effectsEnabled: Boolean get() = !lowQuality
    val scene3dEnabled: Boolean get() = !lowQuality
}

internal class Recovery(
    private val guard: CrashGuard?,
    val debug: Boolean,
) {
    private val reader = Mutex()
    private var checked = false
    val prompt = MutableStateFlow<CrashReport?>(null)

    @Volatile
    var rendering = RenderPolicy(lowQuality = false)
        private set

    fun install() = guard?.install()

    suspend fun load(): CrashReport? =
        reader.withLock {
            if (!checked) {
                val previous = guard?.takePrevious()
                rendering = RenderPolicy(previous?.safeMode == true)
                prompt.value = previous
                checked = true
            }
            prompt.value
        }

    suspend fun clearAfterStableLaunch() {
        val active = guard ?: return
        delay(STABLE_LAUNCH_MS)
        active.clearStableLaunch()
    }

    fun enter(
        id: TitleId?,
        episode: Int? = null,
    ) {
        guard?.enter(id, episode)
    }

    fun normalExit() {
        guard?.enter(null)
        guard?.normalExit()
        prompt.value = null
    }
}

@Composable
internal fun RecoveryHost(
    host: RootHost,
    finish: () -> Unit,
    content: @Composable () -> Unit,
) {
    val recovery = host.graph.recovery
    val title by host.title.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    val dark = settings || title?.manifest?.phone?.dark != false
    SystemBars(dark)
    val previous by recovery.prompt.collectAsState()
    val loaded by host.startup.collectAsState()
    val dismiss: () -> Unit = {
        recovery.prompt.value = null
        if (soloTitle != null) finish()
    }
    val dialog =
        previous?.takeIf { loaded != null }?.let { report ->
            val id = soloTitle ?: report.title
            val close = DialogAction(if (soloTitle == null) "Stay in library" else "Close", dismiss)
            val resume =
                id?.let {
                    DialogAction("Continue") {
                        recovery.prompt.value = null
                        host.open(it)
                    }
                }
            SystemDialog(
                title = "The app closed unexpectedly",
                body = report.explanation(recovery.debug, id != null),
                confirm = resume ?: close,
                secondary = close.takeIf { resume != null },
            )
        }
    val cancel = { host.resetPrompt.value = null }
    val reset = host.resetConfirmation(loaded, cancel)
    StudioTheme(dark = dark, reduceMotion = !recovery.rendering.effectsEnabled) {
        OverlayHost(dialog ?: reset, if (dialog != null) dismiss else cancel, content = content)
    }
}

@Composable
private fun RootHost.resetConfirmation(
    loaded: StartupData?,
    cancel: () -> Unit,
): SystemDialog? {
    val requested by resetPrompt.collectAsState()
    val failure = requested ?: return null
    val titles = loaded?.catalog?.getOrNull()
    val name = titles?.firstOrNull { it.entry.id == failure.failedTitle }?.entry?.name ?: "this story"
    return resetProgressDialog(name, cancel) { startOver(failure) }
}

private fun CrashReport.explanation(
    debug: Boolean,
    canResume: Boolean,
): String =
    buildString {
        if (canResume) {
            append(
                "You can continue from your last save.",
            )
        } else {
            append("You can open a title from the library.")
        }
        if (safeMode) append("\nSafe mode is on. Effects and 3D are off, and image quality is low.")
        if (debug) append("\n\n$debugText")
    }

private const val STABLE_LAUNCH_MS = 60_000L

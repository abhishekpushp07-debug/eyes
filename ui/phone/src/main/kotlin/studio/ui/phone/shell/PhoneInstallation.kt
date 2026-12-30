package studio.ui.phone.shell

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.ScenePlugin

/** [button] is one small button from outside in the status bar. Without one the bar keeps its room for itself. */
public class PhoneTools(
    internal val clock: WallClock,
    internal val links: MessageLinks = MessageLinks(),
    internal val choices: ToolChoices? = null,
    internal val button: (@Composable () -> Unit)? = null,
    internal val dock: @Composable BoxScope.(AppPluginHost) -> Unit = {},
)

/** An installation is scoped to a single episode playback. Plugins receive selectors and capabilities only. */
@Stable
public class PhoneInstallation(
    internal val owner: TitleSession,
    title: TitlePack,
    internal val plugins: Plugins,
    internal val tools: PhoneTools,
    internal val services: () -> PlaybackServices,
) {
    public constructor(
        owner: TitleSession,
        title: TitlePack,
        plugins: Plugins,
        clock: WallClock,
        services: () -> PlaybackServices,
    ) : this(owner, title, plugins, PhoneTools(clock), services)

    /** As it was compiled, whatever phone is in the hand. */
    internal val own = title
    private var look by mutableStateOf<PhoneLook?>(null)

    /** Null as long as the app's own sounds are right. */
    internal var cues by mutableStateOf<ShellCueOverrides?>(null)
        private set

    /** The title as the phone in hand shows it. */
    internal val title: TitlePack get() = look?.title ?: own

    /** For `phoneInHand` alone. */
    internal fun hold(
        look: PhoneLook,
        cues: ShellCueOverrides,
    ) {
        this.look = look
        this.cues = cues
    }

    internal val session = PhoneSession(owner)
    internal val book = PhoneTitle(title)
    internal val start = owner.state.value.view.openingMinute
    internal val openingDay = owner.state.value.view.episodeDate
    internal val apps =
        title.manifest.apps
            .mapNotNull { app -> plugins.app(app.kind)?.let { app to it } }
            .toMap()

    /** The room of a phase that is open at [frame]. */
    internal fun roomAt(frame: SessionState): ScenePlugin? = plugins.scenes.firstOrNull { it.open(frame) != null }

    internal val routes =
        InstalledRoutes(
            apps.keys.map { it.id }.toSet(),
            title.cast.threads.associate {
                it.id to
                    it.host
            },
        )
}

package studio.ui.phone.shell

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.kernel.PhoneId
import studio.kernel.WallClock
import studio.script.model.AppDef
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.ScenePlugin

private const val ONE = 1

/** [button] is one small button from outside in the status bar. Without one the bar keeps its room for itself. */
public class PhoneTools(
    internal val clock: WallClock,
    internal val links: MessageLinks = MessageLinks(),
    internal val choices: ToolChoices? = null,
    internal val button: (@Composable () -> Unit)? = null,
    internal val dock: @Composable BoxScope.(AppPluginHost) -> Unit = {},
)

/**
 * An installation is scoped to a single episode playback, whatever phone is in the hand. Plugins receive selectors and
 * capabilities only. [install] is asked once for every phone that is taken up, with the title as that phone shows it.
 */
@Stable
public class PhoneInstallation(
    internal val owner: TitleSession,
    title: TitlePack,
    private val install: (TitlePack) -> Plugins,
    internal val tools: PhoneTools,
    internal val services: () -> PlaybackServices,
) {
    public constructor(
        owner: TitleSession,
        title: TitlePack,
        plugins: Plugins,
        tools: PhoneTools,
        services: () -> PlaybackServices,
    ) : this(owner, title, { plugins }, tools, services)

    public constructor(
        owner: TitleSession,
        title: TitlePack,
        plugins: Plugins,
        clock: WallClock,
        services: () -> PlaybackServices,
    ) : this(owner, title, plugins, PhoneTools(clock), services)

    /** One phone of the title, or the title itself where it is one phone. Its apps and tools say the names saved on it. */
    private class Held(
        val look: PhoneLook?,
        val title: TitlePack,
        val plugins: Plugins,
    ) {
        val book = PhoneTitle(title)
        val apps =
            title.manifest.apps
                .mapNotNull { app -> plugins.app(app.kind)?.let { app to it } }
                .toMap()
    }

    /** As it was compiled, whatever phone is in the hand. */
    internal val own = title
    private val devices = Phones.all(title)
    internal val isOnePhone: Boolean = devices.isEmpty()

    /** One phone in the file of phones is still one phone, and looks as it would without the file. */
    internal val changesHands: Boolean = devices.size > ONE
    private val phones = mutableMapOf<PhoneId?, Held>()
    private var held by mutableStateOf(held(Phones.inHand(owner.state.value)?.phone))

    /** A phone that comes back still knows what its tools knew. */
    private fun held(phone: PhoneId?): Held =
        phones.getOrPut(phone) {
            val look = devices.find { it.id == phone }?.look(own)
            val title = look?.title ?: own
            Held(look, title, install(title))
        }

    /** For `phoneInHand` alone. Null for a title that is one phone. */
    internal fun take(phone: PhoneId?): PhoneLook? {
        held = held(phone)
        return held.look
    }

    /** Null as long as the app's own sounds are right. */
    internal var cues by mutableStateOf<ShellCueOverrides?>(null)

    /** The evenings that are over, for whoever asks whom he has met. Empty until they are read. */
    internal var past by mutableStateOf(Social.Past.None)

    /** The title as the phone in hand shows it, with the names that are saved there. */
    internal val title: TitlePack get() = held.title
    internal val plugins: Plugins get() = held.plugins
    internal val book: PhoneTitle get() = held.book
    internal val apps: Map<AppDef, AppPlugin> get() = held.apps

    internal val session = PhoneSession(owner)
    internal val start = owner.state.value.view.openingMinute
    internal val openingDay = owner.state.value.view.episodeDate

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

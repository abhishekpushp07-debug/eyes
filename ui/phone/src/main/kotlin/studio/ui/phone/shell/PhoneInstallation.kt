package studio.ui.phone.shell

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import studio.engine.session.TitleSession
import studio.kernel.StoryInstant
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins

public class PhoneTools(
    internal val clock: WallClock,
    internal val links: MessageLinks = MessageLinks(),
    internal val choices: ToolChoices? = null,
    internal val dock: @Composable BoxScope.(AppPluginHost) -> Unit = {},
)

/** An installation is scoped to a single episode playback. Plugins receive selectors and capabilities only. */
public class PhoneInstallation(
    internal val owner: TitleSession,
    internal val title: TitlePack,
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

    internal val start =
        owner.state.value.view
            .let { it.firstStoryTime ?: it.nextTimed ?: StoryInstant(EPOCH) }
    internal val apps =
        title.manifest.apps
            .mapNotNull { app -> plugins.app(app.kind)?.let { app to it } }
            .toMap()
    internal val routes =
        InstalledRoutes(
            apps.keys.map { it.id }.toSet(),
            title.cast.threads.associate {
                it.id to
                    it.host
            },
        )
}

private const val EPOCH = 0L

package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import studio.apps.chat.ChatPlugins
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

internal object PluginWiring {
    val pendingApps: Set<String> = setOf("external")
    val pendingTools: Set<String> = setOf("clock", "compare", "search", "cross")

    fun build(title: TitlePack? = null): Plugins =
        Plugins(
            applications =
                (title?.let(ChatPlugins::forTitle) ?: listOf(ChatPlugins.chat, ChatPlugins.messages)) +
                    listOf(
                        PlaceholderApp("files", "Files") { Icons.Folder },
                        PlaceholderApp("ledger", "Ledger") { Icons.File },
                        PlaceholderApp("evidence", "Evidence") { Icons.Pin },
                        PlaceholderApp("recorder", "Recorder") { Icons.Mic },
                    ),
            tools = listOf(PlaceholderSurface("card"), PlaceholderSurface("dialog")),
        )
}

private class PlaceholderApp(
    override val kind: String,
    private val label: String,
    private val icon: () -> ImageVector,
) : AppPlugin {
    override val defaultIcon: ImageVector get() = icon()
    override val labelKey: String = "app.$kind"

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label)
        }
    }

    override fun badge(state: SessionState): Int =
        state.director.notices.count { (it.context as? OpContext.InApp)?.id?.value == kind }
}

private class PlaceholderSurface(
    override val kind: String,
) : SurfacePlugin {
    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val prompt = request.interaction
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(prompt.prompt)
            for (option in prompt.options) {
                QuietButton(option.label, { host.choose(option.index) }, enabled = !option.tried)
            }
            if (prompt.dismissible || prompt.options.isEmpty()) QuietButton("Close", host::dismiss)
        }
    }
}

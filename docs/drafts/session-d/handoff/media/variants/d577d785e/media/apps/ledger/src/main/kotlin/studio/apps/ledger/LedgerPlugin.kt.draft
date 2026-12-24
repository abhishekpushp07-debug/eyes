package studio.apps.ledger

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import studio.apps.ledger.page.LedgerPage
import studio.apps.ledger.page.PageInk
import studio.apps.ledger.page.display
import studio.apps.ledger.page.renderDayPage
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.ui.kit.Studio
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest

/** The launcher uses the title's app definition. These defaults apply only to missing artwork or labels. */
public class LedgerPlugin private constructor(
    private val owner: TitleSession,
    private val mounted: SessionPhoneHost<AppRoute, SurfaceRequest, *>,
    private val id: AppId,
) : AppPlugin {
    private val reader = NotebookReader(owner, mounted.title.manifest)
    override val kind: String = KIND
    override val defaultIcon: ImageVector get() = Icons.File
    override val labelKey: String = "app.ledger"

    override fun badge(state: SessionState): Int =
        if (mounted.attachedTo(owner) && reader.badged(state)) PENDING else NONE

    internal fun visible(
        state: SessionState,
        route: AppRoute,
        host: AppPluginHost,
    ): LedgerPage? {
        if (host !== mounted || route.app != id || route.thread != null) return null
        if (!mounted.attachedTo(owner)) return null
        return reader.page(state)?.display()
    }

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val state by owner.state.collectAsState()
        if (state !== owner.state.value || !mounted.attachedTo(owner)) return
        val page = remember(state, route, host) { visible(state, route, host) } ?: return
        val colors = Studio.colors
        val prose = Studio.type.narration.copy(color = colors.onPaper, fontStyle = FontStyle.Italic)
        val ink = PageInk(colors.paper, colors.outline, colors.accent, prose, prose)
        val empty = remember(page) { List(page.blanks) { null } }
        renderDayPage(page, empty, ink, actions = null)
    }

    public companion object {
        private const val KIND = "ledger"
        private const val PENDING = 1
        private const val NONE = 0

        public fun attach(
            owner: TitleSession,
            host: SessionPhoneHost<AppRoute, SurfaceRequest, *>,
        ): LedgerPlugin? {
            if (!host.attachedTo(owner)) return null
            val app =
                host.title.manifest.apps
                    .singleOrNull { it.kind == KIND } ?: return null
            return LedgerPlugin(owner, host, app.id)
        }
    }
}

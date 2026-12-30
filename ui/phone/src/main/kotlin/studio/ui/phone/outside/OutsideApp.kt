package studio.ui.phone.outside

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.AppDef
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.installedAppIcon
import studio.ui.phone.shell.reportPhoneHeader

private const val TILE_DP = 48
private const val CORNER_DP = 14
private const val REST = 1f
private const val NONE = 0

/**
 * The page of every app that the title only knows by name: what it has said, and nothing to press. Its notices lead
 * here, and the story can wait here. Without a [session] the kind only has its place in the launcher.
 */
public class OutsideApp(
    private val session: TitleSession? = null,
) : AppPlugin {
    override val kind: String = OUTSIDE
    override val defaultIcon: ImageVector get() = Icons.Grid
    override val labelKey: String = "app.$OUTSIDE"

    /** One plugin stands for all of these apps, so Home counts for each of them by itself: [unreadOf]. */
    override fun badge(state: SessionState): Int = NONE

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        if (session == null || (host as? SessionPhoneHost<*, *, *>)?.attachedTo(session) != true) return
        val app =
            host.title.manifest.apps
                .firstOrNull { it.id == route.app } ?: return
        val frame by session.state.collectAsStateWithLifecycle()
        val rows = remember(frame.view, app) { frame.view.outsideRows(app).toPersistentList() }
        LaunchedEffect(rows) {
            for (row in rows) if (!row.narrated) host.intent(Intent.DismissNotice(frame.playback, row.seq))
        }
        outsidePage(app, rows) { installedAppIcon(host, app, defaultIcon, Studio.colors.accent) }
    }
}

@Composable
internal fun outsidePage(
    app: AppDef,
    rows: PersistentList<AppLine>,
    icon: @Composable () -> Unit,
) {
    val size = Studio.dimens
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        val header = Modifier.fillMaxWidth().reportPhoneHeader().padding(size.space16)
        Row(header, Arrangement.spacedBy(size.space12), Alignment.CenterVertically) {
            val tile = Modifier.size(TILE_DP.dp).background(Studio.colors.surface2, RoundedCornerShape(CORNER_DP.dp))
            Box(tile, contentAlignment = Alignment.Center) { icon() }
            Text(app.label, Modifier.weight(REST).semantics { heading() }, style = Studio.type.title)
        }
        // The newest line is the one he came for, so the page opens at its end.
        val scroll = rememberScrollState(Int.MAX_VALUE)
        LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { scroll.scrollTo(it) } }
        val list =
            Modifier
                .fillMaxWidth()
                .weight(REST)
                .verticalScroll(scroll)
                .padding(bottom = size.space16)
        Column(list, Arrangement.spacedBy(size.space12)) {
            val first = remember { rows.lastOrNull()?.seq ?: NONE }
            for (row in rows) key(row.seq) { appLine(row, arrived = row.seq > first && row == rows.last()) }
        }
    }
}

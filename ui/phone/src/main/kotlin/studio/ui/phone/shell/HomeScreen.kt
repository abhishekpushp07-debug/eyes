package studio.ui.phone.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.AppId

private const val COLUMNS = 4
private const val CELL = 1f
private const val INSET_DP = 12
private val homeInset = INSET_DP.dp

@Stable
internal class HomeLayout(
    apps: List<HomeApp>,
    plugins: Map<AppId, IconContent>,
) {
    private val installed = apps.mapNotNull { app -> plugins[app.id]?.let { app to it } }
    val grid = installed.filterNot { it.first.dock }.chunked(COLUMNS) { it.toPersistentList() }.toPersistentList()
    val dock = installed.filter { it.first.dock }.chunked(COLUMNS) { it.toPersistentList() }.toPersistentList()

    fun bounds(app: AppId): Rect? = installed.firstOrNull { it.first.id == app }?.second?.bounds
}

@Composable
internal fun homeScreen(
    layout: HomeLayout,
    style: TextStyle,
    open: (AppId) -> Unit,
    wallpaper: @Composable () -> Unit,
    badge: @Composable (Int) -> Unit,
) {
    Box {
        wallpaper()
        Column(Modifier.padding(homeInset)) {
            LocalHomeAnswer.current?.prompt?.Show()
            val rows = remember(layout) { layout.grid }
            Column(Modifier.weight(CELL).verticalScroll(rememberScrollState())) {
                rows.forEach { iconRow(it, style, open, badge) }
            }
            layout.dock.forEach { iconRow(it, style, open, badge) }
        }
    }
}

@Composable
private fun iconRow(
    icons: List<Pair<HomeApp, IconContent>>,
    style: TextStyle,
    open: (AppId) -> Unit,
    badge: @Composable (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = homeInset), horizontalArrangement = Arrangement.SpaceEvenly) {
        icons.forEach { (app, content) ->
            Box(Modifier.weight(CELL), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                appIcon(app, content, style, open, badge)
            }
        }
        repeat(COLUMNS - icons.size) { Spacer(Modifier.weight(CELL)) }
    }
}

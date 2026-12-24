package studio.apps.files

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import studio.apps.files.list.FilesList
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

/** The installation supplies the current playback's reveal projection and typed viewer dispatch. */
internal class FilesPlugin(
    override val labelKey: String,
    private val directory: (AppPluginHost) -> StateFlow<FileDirectory?>?,
    private val activate: (AppPluginHost, FileDef) -> Unit,
) : AppPlugin {
    override val kind = "files"
    override val defaultIcon: ImageVector get() = Icons.Folder

    override fun badge(state: SessionState): Int = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val flow = directory(host) ?: return
        key(host, route, flow) {
            val displayed by flow.collectAsState()
            val page = remember(displayed) { page(route, host, displayed) }
            if (page != null) Listing(page, displayed)
        }
    }

    @Composable
    private fun Listing(
        page: Page,
        displayed: FileDirectory?,
    ) {
        val groups = page.files.entries.groupBy { it.details.folder }
        LazyColumn {
            for (folder in displayed?.folders.orEmpty()) {
                val children = groups[folder.id] ?: continue
                item { BasicText(folder.name, Modifier.padding(INSET.dp)) }
                items(children, key = { it.id.value }) { file ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = TARGET.dp)
                                .clickable(role = Role.Button) { page.open(file.id) }
                                .padding(INSET.dp),
                    ) {
                        BasicText(file.details.name)
                        BasicText(file.details.date.format())
                    }
                }
            }
        }
    }

    /** AppRoute.thread is a chat identifier. Never reinterpret it as an asset identifier. */
    fun page(
        route: AppRoute,
        host: AppPluginHost,
        displayed: FileDirectory?,
    ): Page? {
        if (displayed == null || route.thread != null) return null
        val app =
            host.title.manifest.apps
                .singleOrNull { it.id == route.app } ?: return null
        if (app.kind != kind) return null
        val flow = directory(host) ?: return null
        if (flow.value !== displayed || !displayed.belongsTo(host.title.files)) return null
        val files = FilesList.project(displayed.files, FileDef::id) { true }
        return Page(files) { file ->
            if (directory(host) !== flow || flow.value !== displayed) {
                false
            } else {
                activate(host, file)
                true
            }
        }
    }

    class Page(
        val files: FilesList<AssetId, FileDef>,
        private val choose: (FileDef) -> Boolean,
    ) {
        fun open(id: AssetId): Boolean = files.find(id)?.let(choose) == true
    }

    private companion object {
        const val TARGET = 48
        const val INSET = 12
    }
}

private fun FileDirectory.belongsTo(source: FileDirectory?): Boolean {
    if (source == null) return false
    val lookup = source.files.associateBy { it.id }
    val groups = source.folders.associateBy { it.id }
    val seen = mutableSetOf<AssetId>()
    val shown = mutableSetOf<String>()
    return lookup.size == source.files.size && groups.size == source.folders.size &&
        folders.all { shown.add(it.id) && groups[it.id] === it } &&
        files.all { seen.add(it.id) && lookup[it.id] === it && it.details.folder in shown }
}

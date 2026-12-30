package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.StateFlow
import studio.apps.files.list.FileCatalog
import studio.apps.files.list.FileHit
import studio.apps.files.list.FileQueries
import studio.apps.files.list.FilesList
import studio.apps.files.list.fileListing
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.CoroutineContext

/** Install a reader for one playback. The host resolves document, image, archive and register viewers. */
public fun filesApp(
    session: TitleSession,
    labelKey: String,
    background: CoroutineContext,
    lines: (FileDef) -> List<String>,
    activate: (AppPluginHost, FileDef) -> Unit,
): AppPlugin =
    FilesPlugin(
        labelKey,
        { null },
        { host, hit -> activate(host, hit.file) },
        FileQueries(background, lines),
        session,
    )

/** The installation supplies the current playback's reveal projection and typed viewer dispatch. */
internal class FilesPlugin(
    override val labelKey: String,
    private val directory: (AppPluginHost) -> StateFlow<FileDirectory?>?,
    private val activate: (AppPluginHost, FileHit) -> Unit,
    private val queries: FileQueries,
    private val owner: TitleSession? = null,
) : AppPlugin {
    override val kind = "files"
    override val defaultIcon: ImageVector get() = Icons.Folder

    override fun badge(state: SessionState): Int = 0

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val session = owner
        if (session != null) {
            if (host is SessionPhoneHost<*, *, *> && host.attachedTo(session)) {
                key(host, route, session) { mounted(route, host, session) }
            }
            return
        }
        val flow = directory(host) ?: return
        key(host, route, flow) {
            val displayed by flow.collectAsState()
            val current = displayed
            val page = page(route, host, current)
            if (current != null && page != null) {
                fileListing(FileCatalog(current), queries, { hit: FileHit -> page.open(hit) })
            }
        }
    }

    @Composable
    private fun mounted(
        route: AppRoute,
        host: AppPluginHost,
        session: TitleSession,
    ) {
        val frame by session.state.collectAsState()
        if (route.thread != null) return
        val page = remember(session, host.title, frame) { FilesPage.open(session, host.title) } ?: return
        if (!page.attached(route.app, frame)) return
        val directory = page.directory ?: return
        if (!directory.belongsTo(host.title.files)) return
        val contexts =
            host.title.cast.threads
                .filter { it.host == route.app }
                .map { OpContext.InThread(it.id) } +
                OpContext.InApp(route.app)
        val narration =
            contexts
                .flatMap { place -> frame.view.items(place).filter { Phones.holds(frame, place, it.seq) } }
                .filterIsInstance<Item.Narration>()
                .sortedBy { it.seq }
                .flatMap { it.beats }
        fileListing(FileCatalog(directory, narration.toPersistentList()), queries, { hit: FileHit ->
            val valid = page.open(hit.file.id) === hit.file
            if (valid) activate(host, hit)
            valid
        })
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
        return Page(files) { hit ->
            if (directory(host) !== flow || flow.value !== displayed) {
                false
            } else {
                activate(host, hit)
                true
            }
        }
    }

    class Page(
        val files: FilesList<AssetId, FileDef>,
        private val choose: (FileHit) -> Boolean,
    ) {
        fun open(id: AssetId): Boolean = files.find(id)?.let { choose(FileHit(it)) } == true

        fun open(hit: FileHit): Boolean = files.find(hit.file.id) === hit.file && choose(hit)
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

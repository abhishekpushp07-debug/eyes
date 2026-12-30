package studio.apps.files

import studio.apps.files.list.FileHit
import studio.apps.files.list.FilesList
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppRoute

/** A directory belongs to one focused app and one reveal frame. Its rows expire together. */
public class FilesPage private constructor(
    private val session: TitleSession,
    private val frame: SessionState,
    private val displayed: FileDirectory,
    private val app: AppId,
) {
    private val files = FilesList.project(displayed.files, FileDef::id) { true }
    private val current: Boolean get() = session.revealedFiles(frame) === displayed
    public val directory: FileDirectory? get() = displayed.takeIf { current }

    public fun open(id: AssetId): FileDef? = files.find(id)?.takeIf { current }

    /** A global seed address may open one visible old chat only. No title seed table is consulted. */
    internal fun archive(seq: Long): FileHit? {
        if (seq !in Int.MIN_VALUE.toLong() until FIRST_LIVE) return null
        if (frame.director.focus != OpContext.InApp(app)) return null
        val matches = directory?.files?.mapNotNull { it.archiveHit(seq) } ?: return null
        return matches.singleOrNull()?.takeIf { current }
    }

    private fun FileDef.archiveHit(seq: Long): FileHit? {
        val chat = source as? FileContent.OldChat ?: return null
        val items = frame.view.items(OpContext.InThread(chat.id))
        val index = items.binarySearchBy(seq) { it.seq.toLong() }
        val entry = items.getOrNull(index) as? Item.Bubble ?: return null
        if (entry.at == null || entry.body !is Body.Text) return null
        return FileHit(this, index.inc())
    }

    /** Where a road from another app leads: one old chat or one file. Null shows the list. */
    internal fun arrival(route: AppRoute): FileHit? =
        route.at?.let(::archive) ?: (route.target as? Target.File)?.let { open(it.id) }?.let { FileHit(it) }

    internal fun attached(
        route: AppId,
        expected: SessionState,
    ): Boolean = route == app && expected === frame && current

    public companion object {
        private const val FIRST_LIVE = 0L

        public fun open(
            session: TitleSession,
            title: TitlePack,
        ): FilesPage? {
            val frame = session.state.value
            val app =
                when (val context = frame.director.focus) {
                    is OpContext.InApp -> {
                        context.id
                    }

                    is OpContext.InThread -> {
                        title.cast.threads
                            .singleOrNull { it.id == context.id }
                            ?.host
                    }

                    else -> {
                        null
                    }
                }
            if (app == null || title.manifest.apps.none { it.id == app && it.kind == "files" }) return null
            val displayed = session.revealedFiles(frame) ?: return null
            return FilesPage(session, frame, displayed, app)
        }
    }
}

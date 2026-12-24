package studio.apps.files

import studio.apps.files.list.FilesList
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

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

    internal fun attached(
        route: AppId,
        expected: SessionState,
    ): Boolean = route == app && expected === frame && current

    public companion object {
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

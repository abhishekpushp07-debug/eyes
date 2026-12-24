package studio.apps.files

import studio.apps.files.list.FilesList
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

/** Bind choices in the files context to the very same frame that supplied the directory. */
public class FilesPage private constructor(
    private val session: TitleSession,
    private val frame: SessionState,
    private val displayed: FileDirectory,
) {
    private val files = FilesList.project(displayed.files, FileDef::id) { true }
    private val current: Boolean get() = session.revealedFiles(frame) === displayed
    public val directory: FileDirectory? get() = displayed.takeIf { current }
    public val question: InteractionView? get() = frame.interaction?.takeIf { current && it.present == Presentation.CARD }

    public fun open(id: AssetId): FileDef? = files.find(id)?.takeIf { current }

    public fun choose(
        position: Int,
        accepted: (Boolean) -> Unit,
    ): Boolean {
        val ask = question ?: return false
        val option = ask.options.getOrNull(position)?.takeUnless { it.tried } ?: return false
        session.playFrom(frame, Input.Choose(ask.index, option.index)) { ok, _ -> accepted(ok) }
        return true
    }

    public companion object {
        public fun open(
            session: TitleSession,
            title: TitlePack,
        ): FilesPage? {
            val frame = session.state.value
            val app =
                when (val context = frame.director.focus) {
                    is OpContext.InApp -> context.id
                    is OpContext.InThread -> title.cast.threads.singleOrNull { it.id == context.id }?.host
                    else -> null
                }
            if (title.manifest.apps.none { it.id == app && it.kind == "files" }) return null
            val displayed = session.revealedFiles(frame) ?: return null
            return FilesPage(session, frame, displayed)
        }
    }
}

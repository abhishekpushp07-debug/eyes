package studio.surfaces.tool

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

/** Test host for the production controls. Record the actual actor receipt after each press. */
internal class MountedTool private constructor(
    private val session: TitleSession,
    private val ui: CoroutineScope,
    private val playback: Long,
    index: Int,
    private val answered: (Input, Boolean) -> Unit,
) {
    private val flow = ToolFlow(index)
    private var active: Control? = null
    private var posting: Control? = null
    private var waitingForReply = false

    val prompt: ToolPrompt get() = flow.prompt

    fun start() {
        if (refresh() != null) flow.start()
    }

    fun expand() {
        if (refresh() == null) return
        active = null
        flow.expand()
    }

    fun back(): Boolean {
        val shown = active != null
        active = null
        return flow.back() || shown
    }

    fun retire() {
        active = null
        posting = null
        flow.onReply(stillOpen = false)
    }

    /** Refresh on each publication. A temporarily hidden prompt is not evidence of completion. */
    fun refresh(): InteractionView? {
        if (prompt == ToolPrompt.CLOSED) return null
        val frame = session.state.value
        if (!ui.isActive || frame.playback != playback || frame.status != SessionStatus.PLAYING) return close()
        if (posting != null) return null
        if (active?.matches(frame) == false) active = null
        if (!frame.interactive()) return null
        val question = frame.tool()?.takeIf { it.index == flow.interaction } ?: return close()
        if (waitingForReply) {
            waitingForReply = false
            flow.onReply(stillOpen = true)
        }
        return question
    }

    /** Authorize against current visible content and allowed kinds. A picker never sees the target table. */
    fun present(allow: (Target) -> Boolean = { false }): SurfaceHost<Target>? {
        val question = refresh() ?: return null
        if (prompt != ToolPrompt.PINNED) return null
        val frame = session.state.value
        if (!frame.interactive() || frame.playback != playback || frame.interaction != question) return null
        val receipt = Control(frame, question).also { active = it }
        return ToolControls(session, frame, receipt, allow)
    }

    private fun close(): Nothing? {
        retire()
        return null
    }

    private inner class Control(
        private val original: SessionState,
        private val question: InteractionView,
    ) : SurfaceHost<Target> {
        fun matches(frame: SessionState): Boolean =
            frame.view === original.view && frame.director.focus == original.director.focus &&
                frame.playback == original.playback && frame.interactive()

        override fun submit(target: Target) {
            dispatch(Input.Submit(question.index, target))
        }

        override fun choose(optionIndex: Int) {
            dispatch(Input.Choose(question.index, question.options[optionIndex].index))
        }

        override fun dismiss() {
            if (active === this) active = null
        }

        private fun dispatch(input: Input) {
            if (!ui.isActive || active !== this || posting != null) return
            active = null
            posting = this
            session.playFrom(original, input) { accepted, _ ->
                ui.launch { complete(input, accepted) }
            }
        }

        private fun complete(
            input: Input,
            accepted: Boolean,
        ) {
            if (posting !== this) return
            if (session.state.value.playback != playback) {
                retire()
                return
            }
            posting = null
            waitingForReply = accepted
            refresh()
            answered(input, accepted)
        }
    }

    companion object {
        fun open(
            session: TitleSession,
            ui: CoroutineScope,
            answered: (Input, Boolean) -> Unit,
        ): MountedTool? {
            val frame = session.state.value
            if (!ui.isActive || !frame.interactive()) return null
            val question = frame.tool() ?: return null
            return MountedTool(session, ui, frame.playback, question.index, answered)
        }
    }
}

private fun SessionState.tool(): InteractionView? = interaction?.takeIf { it.present == Presentation.TOOL }

private fun SessionState.interactive() =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null && director.mode == DirectorMode.IDLE

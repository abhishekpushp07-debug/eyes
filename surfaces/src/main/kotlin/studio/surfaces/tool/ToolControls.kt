package studio.surfaces.tool

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

/** The phone owns dispatch and acknowledgement. Only this exact display may forward a press to it. */
internal class ToolControls(
    private val session: TitleSession,
    private val initial: SessionState,
    private val receiver: SurfaceHost<Target>,
    private val allow: (Target) -> Boolean,
) : SurfaceHost<Target>,
    AutoCloseable {
    private val prompt = checkNotNull(initial.interaction)
    private val flow = ToolFlow(prompt.index).apply { start() }
    private var validating = false

    fun current(): Boolean {
        val frame = session.state.value
        return flow.prompt == ToolPrompt.PINNED && frame.playback == initial.playback &&
            frame.view === initial.view && frame.director.focus == initial.director.focus &&
            frame.decisionContext != null && prompt.present == Presentation.TOOL
    }

    override fun choose(optionIndex: Int) {
        val option = prompt.options.getOrNull(optionIndex) ?: return
        if (!validating && !option.tried && current()) receiver.choose(optionIndex)
    }

    override fun submit(target: Target) {
        if (validating || target is Target.Pick || !current()) return
        validating = true
        val allowed =
            try {
                allow(target)
            } finally {
                validating = false
            }
        if (allowed && current()) receiver.submit(target)
    }

    override fun dismiss() {
        if (!current()) return
        close()
        receiver.dismiss()
    }

    override fun close() {
        flow.onReply(stillOpen = false)
    }
}

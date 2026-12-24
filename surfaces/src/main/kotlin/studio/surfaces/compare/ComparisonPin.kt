package studio.surfaces.compare

import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/** A board action uses the picker's exact revealed candidates. Do not inspect the matching answers. */
public fun TitleSession.acceptsComparisonPin(
    frame: SessionState,
    id: PinId,
): Boolean {
    if (state.value !== frame) return false
    val prompt = frame.interaction?.takeIf { it.tool == "compare" } ?: return false
    val view = frame.argumentView(prompt)?.takeIf { it.fields.label("form") == "pick" } ?: return false
    val choice = view.selection(argumentFiles(frame))
    return choice.left != null && choice.picker.candidates.any { it.target == Target.Pin(id) } && state.value === frame
}

/** Use the same typed submission as the compare picker, after the destination takes focus. */
public fun TitleSession.submitComparisonPin(
    frame: SessionState,
    id: PinId,
) {
    if (!acceptsComparisonPin(frame, id)) return
    val line = selectors.comparisonSource() ?: return
    if (frame.director.focus != OpContext.InThread(line.thread)) return
    val prompt = frame.interaction ?: return
    playFrom(frame, Input.Submit(prompt.index, Target.Pin(id))) { _, _ -> }
}

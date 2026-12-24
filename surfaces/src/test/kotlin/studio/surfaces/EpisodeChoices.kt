package studio.surfaces

import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest

/** Same position-to-visible-option conversion as the phone shell. The oracle is not passed in. */
internal class EpisodeChoices(
    private val phone: ToolSession,
    private val prompt: InteractionView,
) : SurfaceHost<Target> {
    private val frame = phone.state
    private var sent = false

    override fun choose(optionIndex: Int) {
        check(!sent)
        val option = prompt.options[optionIndex]
        check(!option.tried && frame.interaction == prompt)
        sent = true
        phone.session.playFrom(frame, Input.Choose(prompt.index, option.index)) { accepted, _ ->
            check(accepted)
        }
    }

    override fun submit(target: Target) = error("No free-form answer on a card")

    override fun dismiss() = error("Unexpected card dismissal")

    fun pick(label: String) {
        val plugin = sessionCard(phone.session, emptySet())
        val request = SurfaceRequest(plugin.kind, prompt)
        spokenScreen({ plugin.Surface(request, this) }) {
            pick(label)
            if (!sent) pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
            check(sent)
        }
    }
}

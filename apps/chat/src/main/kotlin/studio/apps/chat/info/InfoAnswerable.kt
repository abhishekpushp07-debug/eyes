package studio.apps.chat.info

import studio.engine.vm.Input
import studio.script.model.ir.VisibleInfo

/** Keep the same stable source keys when a roster entry moves or another member leaves. */
internal class InfoAnswerable(
    private val source: VisibleInfo,
    private val interaction: Int,
    private val current: () -> VisibleInfo?,
) {
    fun answer(target: InfoTarget): Input.Submit? {
        if (current() !== source) return null
        val row = source.target(target.key) ?: return null
        return Input.Submit(interaction, row)
    }

    /** Use for both the embedded and standalone group screen. The existing scroll listener owns read events. */
    fun actions(
        read: () -> Unit,
        select: (Input.Submit) -> Unit,
    ): InfoActions =
        InfoActions(
            read = { if (current() === source) read() },
            answer = { target -> answer(target)?.let(select) },
        )
}

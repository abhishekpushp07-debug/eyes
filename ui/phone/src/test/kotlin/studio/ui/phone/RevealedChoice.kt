package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.shell.ToolChoices
import kotlin.test.assertSame

internal class RevealedChoice(
    private val actor: TitleSession,
) : ToolChoices {
    private val row = OptionView(FIRST, "Shown", false)
    var count = FIRST
        private set

    override fun options(frame: SessionState) = persistentListOf(row)

    override fun confirm(
        frame: SessionState,
        option: OptionView,
        completed: (Boolean) -> Unit,
    ): Boolean {
        assertSame(row, option)
        val item =
            frame.view
                .items(chat)
                .filterIsInstance<Item.Bubble>()
                .single()
        count++
        actor.playFrom(frame, Input.Submit(FIRST, chat.id, item.seq)) { accepted, _ -> completed(accepted) }
        return true
    }

    private companion object {
        const val FIRST = 0
    }
}

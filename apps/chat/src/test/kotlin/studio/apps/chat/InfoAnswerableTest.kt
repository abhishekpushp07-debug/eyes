package studio.apps.chat

import studio.apps.chat.info.InfoAnswerable
import studio.apps.chat.info.InfoTarget
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.InfoPage
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.VisibleInfo
import studio.script.model.ir.reveal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.script.model.ir.InfoTarget as SourceRow

internal class InfoAnswerableTest {
    @Test
    fun standaloneActionsKeepTheSourceRowAndRevokeOnRewind() {
        val thread = ThreadId("group")
        val pin = PinnedEntry("notice", "Notice")
        val page = InfoPage(thread, ContactId("author"), StoryInstant(ONE), "", listOf(pin), emptyList(), ONE)
        val source = checkNotNull(page.reveal(ONE, emptyMap(), emptyList()))
        var current: VisibleInfo? = source
        val answerable = InfoAnswerable(source, QUESTION) { current }
        val selected = mutableListOf<Input.Submit>()
        var reads = QUESTION
        val standalone = answerable.actions({ reads++ }, selected::add)
        val refreshed = answerable.actions({ reads++ }, selected::add)
        val expected = Input.Submit(QUESTION, SourceRow(thread, pin.row))
        for (actions in listOf(standalone, refreshed)) {
            checkNotNull(actions.answer)(InfoTarget(pin.row))
            actions.read()
        }
        assertEquals(listOf(expected, expected), selected)
        assertNull(answerable.answer(InfoTarget("unknown")))
        current = page.reveal(ONE.dec(), emptyMap(), emptyList())
        for (actions in listOf(standalone, refreshed)) {
            checkNotNull(actions.answer)(InfoTarget(pin.row))
            actions.read()
        }
        assertEquals(listOf(expected, expected), selected)
        assertNull(answerable.answer(InfoTarget(pin.row)))
        assertEquals(selected.size, reads)
    }

    private companion object {
        const val ONE = 1L
        const val QUESTION = 0
    }
}

package studio.apps.chat

import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.arrivalDistance
import studio.apps.chat.timeline.ArrivalKind
import studio.apps.chat.timeline.AutoScroll
import studio.apps.chat.timeline.NewRows
import studio.apps.chat.timeline.ScrollRequest
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The sequence numbers and distances identify the three focused arrivals.
@Suppress("MagicNumber")
class ArrivalRoutingTest {
    @Test
    fun onlyTheOwnerPlaysTheTickAndCoveredThreadsKeepTheirChip() {
        val id = ThreadId("here")
        val scroll = AutoScroll()
        val open = ConversationFocus(id, false)
        assertTrue(open.exposes(id))
        val bottom = arrivalDistance(false, false) { 0f }
        assertEquals(ScrollRequest.SpringToBottom, scroll.reveal(1, ArrivalKind.INCOMING, bottom))
        assertNull(scroll.chip)
        val away = arrivalDistance(false, false) { 200f }
        assertEquals(ScrollRequest.Stay, scroll.reveal(2, ArrivalKind.INCOMING, away))
        assertFalse(open.copy(visibleThread = ThreadId("other")).exposes(id))
        assertFalse(open.copy(visibleThread = null).exposes(id))
        assertEquals(NewRows(2, 1), scroll.chip)
        val covered = open.copy(coveredByViewerOrInfo = true)
        assertFalse(covered.exposes(id))
        val hidden = arrivalDistance(covered.coveredByViewerOrInfo, false) { 0f }
        assertEquals(ScrollRequest.Stay, scroll.reveal(5, ArrivalKind.INCOMING, hidden))
        assertEquals(NewRows(2, 2), scroll.chip)
        assertEquals(hidden, arrivalDistance(false, true) { 0f })
        assertEquals(ScrollRequest.FirstNew(2), scroll.tapChip())
        assertEquals(3, focusedTicks())
    }

    /** The phone owns the one incoming tick. Count actual session signals, with no second chat callback. */
    private fun focusedTicks(): Int {
        val fixture = MediaSessionFixture()
        val sender =
            fixture.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            fixture.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val ops =
            listOf(
                Op.Enter(fixture.context),
                Op.Say(sender, Body.Text("Ready?")),
                Op.Say(player, Body.Text("Yes")),
                Op.Say(sender, Body.Text("One")),
                Op.Say(sender, Body.Text("Two")),
                Op.Say(sender, Body.Text("Three")),
                Op.Say(player, Body.Text("Thanks")),
                Op.Lock("Done", true),
            )
        val pack = EpisodePack(fixture.pack.header, ops).withAssets(false, emptyList()).withHashes()
        return fixture.playing(pack).use { time ->
            val session = time.director
            prepare(time, fixture.context)
            var ticks = 0
            val incoming =
                time.observe(session.cues) {
                    if (it.context == fixture.context && it.id == "message.incoming") ticks++
                }
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            incoming.cancel()
            ticks
        }
    }

    private fun prepare(
        time: MediaSession,
        context: OpContext.InThread,
    ) {
        val session = time.director
        time.advanceUntilIdle()
        val notice =
            session.state.value.director.notices
                .last()
        session.intent(Intent.Unlock(notice))
        session.intent(Intent.Focus(context))
        time.advanceUntilIdle()
    }
}

package studio.apps.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.Counters
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InstalledTimelineGestureTest {
    private val fixture = MediaSessionFixture()
    private val words = ChatStrings(fixture.words)
    private val stamp = StoryInstant(fixture.pack.header.date, StoryClock(MORNING))
    private val pin = PinId("pass")
    private val answer = OptionDef("Show pass", pins = listOf(pin))
    private val prompt = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, listOf(answer))
    private val latest = "↓ " + words.divider(TWO)
    private val pack = passage()

    @Test
    fun followReadHoldAndReturnToTheQuotedQuestion() {
        fixture.playing(pack).use { time ->
            val visit = TimelinePassage(fixture, time, pack, Counters())
            visit.open()
            visit.reveal(HISTORY)
            visit.readThrough(visit.items.size)
            visit.mount { view, graph ->
                view.followArrival(visit)
                view.followTyping(visit)
                view.holdThenRead(visit)
                view.tapLatest()
                view.sendProof(visit, graph)
                view.tapQuote()
            }
        }
    }

    @Test
    fun heldArrivalNeedsVisibleDwellBeforeItIsRead() {
        fixture.playing(pack).use { time ->
            val visit = TimelinePassage(fixture, time, pack)
            visit.open()
            visit.reveal(HISTORY)
            visit.readThrough(visit.items.size - TWO)
            val previous = visit.items[visit.items.size - TWO].seq
            val session = visit.session.state

            visit.mount { view, _ ->
                view.settleChat(TWO)
                val list = view.timelineNode().boundsInRoot
                val top = view.messageNode(LAST).boundsInRoot.top
                val finger = TimelineFinger(view, Offset(list.right - EDGE, list.top + INSET))
                visit.reveal(HISTORY.inc())
                val incoming = visit.items.last().seq
                // The display uses Android elapsed time. Drain the session writer without advancing the story.
                view.settleChat(DWELL_FRAMES)
                time.advance(NOW)
                assertEquals(top, view.messageNode(LAST).boundsInRoot.top)
                view.checkChip("↓ " + words.divider(ONE))
                assertEquals(previous, session.value.readThrough[fixture.thread])

                finger.lift()
                view.settleChat(SETTLE)
                assertEquals(BOTTOM, view.distance())
                view.messageNode(ARRIVAL)
                view.settleChat(DWELL_FRAMES)
                time.advance(NOW)
                assertEquals(incoming, session.value.readThrough[fixture.thread])
            }
        }
    }

    private fun ComposeView.followArrival(visit: TimelinePassage) {
        val old = messageNode(LAST).boundsInRoot.top
        visit.reveal(HISTORY.inc())
        val movement = mutableListOf<Float>()
        repeat(SETTLE) { frame ->
            settleChat(ONE)
            val before = messageNode(LAST).boundsInRoot
            if (frame == FIRST) assertEquals(old, before.top)
            val new = chatNodes().firstOrNull { it.chatLabel()?.contains(ARRIVAL) == true && !it.boundsInRoot.isEmpty }
            if (new != null) movement.add(new.boundsInRoot.top - before.bottom)
        }
        val key =
            visit.items
                .last()
                .seq
                .toLong()
        assertEquals(true, visit.counters?.prepared?.get(key), "The incoming text was cold on its first draw")
        // Relative motion separates the entering bubble from the spring moving the entire list.
        assertTrue(movement.distinct().size >= MIN_STEPS, movement.toString())
        assertTrue(movement.first() > movement.last(), movement.toString())
        val corners = BubbleSpec.corners(outgoing = false, last = false, density = UNIT)
        assertEquals(corners.gapAfter.toFloat(), movement.last())
        assertEquals(BOTTOM, distance())
    }

    private fun ComposeView.followTyping(visit: TimelinePassage) {
        val top = messageNode(ARRIVAL).boundsInRoot.top
        visit.until { fixture.context in it.director.typing }
        settleChat(SETTLE)
        assertTrue(messageNode(ARRIVAL).boundsInRoot.top < top)
        assertEquals(BOTTOM, distance())
        visit.reveal(HISTORY + TWO)
        settleChat(SETTLE)
        assertEquals(BOTTOM, distance())
        assertTrue(messageNode(REPLY).boundsInRoot.top < timelineNode().boundsInRoot.bottom)
    }

    private fun ComposeView.holdThenRead(visit: TimelinePassage) {
        val list = timelineNode().boundsInRoot
        val start = Offset(list.right - EDGE, list.top + INSET)
        val finger = TimelineFinger(this, start)
        val old = messageNode(ARRIVAL).boundsInRoot.top
        visit.reveal(HISTORY + THREE)
        settleChat(HOLD)
        assertEquals(old, messageNode(ARRIVAL).boundsInRoot.top)
        checkChip("↓ " + words.divider(ONE))
        finger.moveBy(SLOP)
        finger.moveBy(DRAG)
        settleChat(HOLD)
        val held = messageNode(READING).boundsInRoot.top
        finger.moveBy(BOTTOM)
        finger.lift()
        settleChat(HOLD)
        assertEquals(held, messageNode(READING).boundsInRoot.top)
        assertTrue(distance() > BOTTOM)
        val day = words.dateLabel(stamp.date, stamp.date)
        assertTrue(day in chatTexts(), "The floating day did not appear")
        val history = timelineNode().boundsInRoot
        val date = timelineText(day).boundsInRoot
        assertTrue(date.height > BOTTOM && date.bottom <= history.top, "The date covers the top reading line")
        settleChat(FADE)
        assertEquals(history, timelineNode().boundsInRoot)
        assertEquals(held, messageNode(READING).boundsInRoot.top)
        assertFalse(day in chatTexts(), "The floating day never faded")
        val anchor = messageNode(READING).boundsInRoot.top
        visit.reveal(HISTORY + FOUR)
        settleChat(SETTLE)
        assertEquals(anchor, messageNode(READING).boundsInRoot.top)
        checkChip(latest)
    }

    private fun ComposeView.checkChip(text: String) {
        val chip = timelineText(text).boundsInRoot
        val send = chatNodes().single { it.chatLabel() == fixture.words.text(LexKeys.LIVE_SEND) }
        assertTrue(timelineNode().boundsInRoot.bottom <= chip.top)
        assertTrue(chip.bottom <= send.boundsInRoot.top)
    }

    private fun ComposeView.tapLatest() {
        TimelineFinger(this, timelineText(latest).boundsInRoot.center).lift()
        settleChat(SETTLE)
        assertEquals(BOTTOM, distance())
        assertFalse(latest in chatTexts())
        messageNode(HELD)
        messageNode(WHILE_READING)
    }

    private fun ComposeView.sendProof(
        visit: TimelinePassage,
        graph: InstalledChat,
    ) {
        visit.until { it.interaction != null }
        settleChat(SETTLE)
        val attach = graph.host.lex.text(LexKeys.EVIDENCE_ATTACH)
        val actions = chatNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        assertTrue(actions.first { it.label == attach }.action())
        settleChat(SETTLE)
        val tile = chatNodes().single { PASS in it.chatLabel().orEmpty() && !it.boundsInRoot.isEmpty }
        assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action)())
        settleChat(SETTLE)
        visit.time.advance(NOW)
        settleChat(SETTLE)
        visit.until { it.director.ready != null }
        settleChat(SETTLE)
        timelineText(PASS)
    }

    private fun ComposeView.tapQuote() {
        val preview = timelineText(QUESTION)

        // The sent proof also speaks the full question. Measure the original selectable message.
        fun sourceTop() =
            chatNodes()
                .single {
                    it.chatLabel() == QUESTION && SemanticsActions.OnLongClick in it.config && !it.boundsInRoot.isEmpty
                }.boundsInRoot.top
        val before = sourceTop()
        TimelineFinger(this, preview.boundsInRoot.center).lift()
        settleChat(SETTLE)
        val after = sourceTop()
        val card = timelineText(PASS).boundsInRoot.bottom
        assertTrue(after > before, "The quote did not move its source into the middle")
        assertEquals(timelineNode().boundsInRoot.center.y, (after + card) / TWO, CARD_PADDING)
    }

    private fun ComposeView.distance() = timelineNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun passage(): EpisodePack {
        val sender =
            fixture.cast.contacts
                .single { it.kind == ContactKind.PERSON }
                .id
        val player =
            fixture.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val script =
            buildList {
                add(Op.Enter(fixture.context))
                add(Op.Grant(pin, GrantMode.AUTO))
                repeat(HISTORY) { add(Op.Say(sender, Body.Text("Note ${it.inc()}."), stamp + it.toLong())) }
                val lines = listOf(ARRIVAL, REPLY, HELD, WHILE_READING, QUESTION)
                for (line in lines) add(Op.Say(sender, Body.Text(line), stamp + size.toLong()))
                add(Op.Ask(FIRST))
                repeat(TAIL) { add(Op.Say(sender, Body.Text("Update ${it.inc()}."), stamp + size.toLong())) }
                add(Op.Say(player, Body.Text("Thank you.")))
                add(Op.Lock("Done", true))
            }
        val pins = listOf(PinDef(pin, PASS, ""))
        return EpisodePack(fixture.pack.header, script, listOf(prompt), pins = pins).withHashes()
    }

    private companion object {
        const val HISTORY = 24
        const val LAST = "Note 24."
        const val READING = "Note 16."
        const val ARRIVAL = "The doors are open."
        const val REPLY = "Still waiting at the entrance."
        const val HELD = "There is a queue."
        const val WHILE_READING = "Use the side door."
        const val QUESTION = "Do you have your pass?"
        const val PASS = "Entry pass"
        const val MORNING = 540
        const val TAIL = 7
        const val SETTLE = 32
        const val DWELL_FRAMES = 24
        const val HOLD = 12
        const val FADE = 70
        const val MIN_STEPS = 3
        const val EDGE = 20f
        const val INSET = 58f
        const val SLOP = 32f
        const val DRAG = 220f
        const val CARD_PADDING = 28f
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val UNIT = 1f
        const val BOTTOM = 0f
        const val NOW = 0L
    }
}

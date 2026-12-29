package studio.engine.query

import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The numbers are items and ops of the small stories written beside them.
@Suppress("MagicNumber")
internal class WatchWindowsTest {
    private fun WatchStory.readers(thread: ThreadId = ONA_CHAT): List<Set<ContactId>> =
        (0..world.seq).map { at(it).readersOf(thread) }

    private fun WatchStory.itemsRead(): List<Int> =
        at().let { now ->
            val rows = now.frame.view.items(OpContext.InThread(ONA_CHAT))
            rows.filter { item -> now.windows(ONA_CHAT).any { it.read(item) } }.map { it.seq }
        }

    @Test
    fun aWindowOpensWithItsFirstItemAndShutsBeforeItsLast() {
        val lines = List(5) { say(ONA, "Line $it") }
        val story = WatchStory(listOf(rule(from = 2, until = 4)), listOf(inThread(ONA_CHAT)) + lines)
        assertEquals(listOf(emptySet(), emptySet(), setOf(RASK), setOf(RASK), emptySet(), emptySet()), story.readers())
        assertEquals(listOf(2, 3), story.itemsRead())
        assertEquals(List(6) { emptySet() }, story.readers(TOVE_CHAT))
    }

    @Test
    fun theLinkIsCutBetweenTwoMessages() {
        val cut = question("CUT" to listOf(say(PLAYER, "After")), "KEEP" to emptyList())
        val ops = listOf(inThread(ONA_CHAT), say(PLAYER, "Before"), Op.Ask(0), say(ONA, "Yes"))
        val story = WatchStory(listOf(rule(given = "-CUT")), ops, listOf(cut)).play(Input.Send)
        val asked = story.frame()
        assertEquals(setOf(RASK), story.of(asked).readersOf(ONA_CHAT))
        story.play(Input.Choose(0, 0))
        assertEquals(emptySet(), story.at(1).readersOf(ONA_CHAT), "the answer counts before its first line")
        assertEquals(setOf(RASK), story.of(asked).readersOf(ONA_CHAT), "a frame from before the answer stands")
        assertEquals(listOf(1), story.itemsRead())
        val scrolls = WatchStory(listOf(rule(given = "-CUT", past = true)), ops, listOf(cut))
        assertEquals(
            listOf(1),
            scrolls.play(Input.Send, Input.Choose(0, 0)).itemsRead(),
            "nobody scrolls up to what came after",
        )
        val kept = WatchStory(listOf(rule(given = "-CUT")), ops, listOf(cut)).play(Input.Send, Input.Choose(0, 1))
        assertEquals(listOf(1, 2, 3), kept.itemsRead())
    }

    @Test
    fun whatWasGrantedLaterReadsFromTheNextItemOn() {
        val grant = question("GIVEN" to listOf(say(ONA, "Thanks")))
        val ops = listOf(inThread(ONA_CHAT), say(ONA, "One"), say(ONA, "Two"), Op.Ask(0), say(ONA, "Four"))
        val late = WatchStory(listOf(rule(given = "GIVEN")), ops, listOf(grant)).play(Input.Choose(0, 0))
        assertEquals(listOf(3, 4, 5), late.itemsRead())
        val scrolls =
            WatchStory(
                listOf(rule(given = "GIVEN", past = true)),
                ops,
                listOf(grant),
            ).play(Input.Choose(0, 0))
        assertEquals(listOf(1, 2, 3, 4, 5), scrolls.itemsRead())
    }

    @Test
    fun whoeverScrollsUpFindsDeletedWordsGone() {
        val grant = question("GIVEN" to listOf(say(ONA, "Thanks")))
        val ops = listOf(inThread(ONA_CHAT), say(ONA, "One"), pill("msg.deleted", "who" to "Ona"), Op.Ask(0))
        val story = WatchStory(listOf(rule(given = "GIVEN", past = true)), ops, listOf(grant)).play(Input.Choose(0, 0))
        assertEquals(listOf(1, 3, 4), story.itemsRead())
        assertEquals(
            listOf(1, 2),
            WatchStory(listOf(rule(past = true)), ops, listOf(grant)).itemsRead(),
            "he was there when it came",
        )
    }

    @Test
    fun aWindowCarriedInIsOpenBeforeTheFirstItemAndACarriedCutKeepsItShut() {
        val ops = listOf(inThread(ONA_CHAT), say(ONA), say(ONA))
        assertEquals(List(3) { setOf(RASK) }, WatchStory(listOf(rule()), ops).readers())
        val cut = WatchStory(listOf(rule(given = "-CUT")), ops, carried = setOf(FlagId("CUT")))
        assertEquals(List(3) { emptySet() }, cut.readers())
        val granted = WatchStory(listOf(rule(given = "GIVEN")), ops, carried = setOf(FlagId("GIVEN")))
        assertEquals(List(3) { setOf(RASK) }, granted.readers())
    }

    @Test
    fun aBorderInABranchCountsOnlyWhereTheBranchWasPlayed() {
        val ask = question("LEFT" to emptyList(), "RIGHT" to emptyList())
        val ops =
            listOf(
                inThread(ONA_CHAT),
                say(ONA, "One"),
                Op.Ask(0),
                Op.JumpUnless(flags("LEFT"), 5),
                say(ONA, "Only left"),
                say(ONA, "Both"),
            )
        val opens = listOf(rule(from = 4))
        assertEquals(listOf(3, 4), WatchStory(opens, ops, listOf(ask)).play(Input.Choose(0, 0)).itemsRead())
        assertEquals(emptyList(), WatchStory(opens, ops, listOf(ask)).play(Input.Choose(0, 1)).itemsRead())
        val shuts = listOf(rule(until = 4))
        assertEquals(listOf(1, 2), WatchStory(shuts, ops, listOf(ask)).play(Input.Choose(0, 0)).itemsRead())
        assertEquals(listOf(1, 2, 3), WatchStory(shuts, ops, listOf(ask)).play(Input.Choose(0, 1)).itemsRead())
    }

    @Test
    fun aLateAnswerBelongsToTheMomentItWasGivenAndNotToItsQuestion() {
        val late = question("LATER" to listOf(say(PLAYER, "Late")), resolve = Resolution.OPTIONAL)
        val ops = listOf(inThread(ONA_CHAT), Op.Ask(0), say(ONA, "One"), say(ONA, "Shut"), say(PLAYER, "Main"))
        val story = WatchStory(listOf(rule(until = 3)), ops, listOf(late)).play(Input.Choose(0, 0))
        assertEquals(listOf(1), story.itemsRead())
    }

    @Test
    fun aPillOpensAndShutsLikeAnOp() {
        val shut = pill("watch.closed", "rule" to "lamp")
        val open = pill("watch.opened", "rule" to "lamp")
        val other = pill("watch.closed", "rule" to "desk")
        val ops = listOf(inThread(ONA_CHAT), say(ONA), shut, say(ONA), open, say(ONA), other, say(ONA))
        val story = WatchStory(listOf(rule()), ops)
        assertEquals(listOf(1, 5, 7), story.itemsRead(), "the pills themselves are rows that no screen shows")
        assertEquals(listOf(0, 1, 4, 5, 6, 7), (0..7).filter { story.at(it).readersOf(ONA_CHAT).isNotEmpty() })
    }

    @Test
    fun nothingThatIsStillHiddenChangesAnAnswerAndAReplayGivesTheSame() {
        val cut = question("CUT" to listOf(say(PLAYER, "After")))
        val opened = pill("watch.opened", "rule" to "desk")
        val ops = listOf(inThread(ONA_CHAT), say(ONA), Op.Ask(0), say(ONA), opened, say(ONA), say(ONA))
        val rules =
            listOf(
                rule(given = "-CUT", until = 3),
                rule("desk", TOVE, from = NO_OP),
                rule("late", STRANGER, from = 6),
            )
        val story = WatchStory(rules, ops, listOf(cut)).play(Input.Choose(0, 0))
        val short = WatchStory(rules, ops.take(4), listOf(cut)).play(Input.Choose(0, 0))
        for (seq in 0..short.world.seq) {
            assertEquals(
                short.at(seq).readersOf(ONA_CHAT),
                story.at(seq).readersOf(ONA_CHAT),
            )
        }
        assertEquals(story.readers(), story.replayed().readers())
        assertEquals(setOf(STRANGER), story.at().readersOf(ONA_CHAT) - TOVE)
        assertTrue(TOVE in story.at().readersOf(ONA_CHAT))
    }

    @Test
    fun whoeverIsInTheGroupByNowNeedsNoWindow() {
        val rask = "who" to "Rask"
        val ops =
            listOf(
                inThread(CLUB),
                say(ONA),
                pill("group.added", rask),
                say(TOVE),
                inThread(ONA_CHAT),
                pill("group.removed", rask),
                inThread(CLUB),
                pill("group.left", "who" to "Tove"),
                pill("group.removed", rask),
                pill("group.created", "who" to "Rask", "members" to "Ona, Tove"),
            )
        val readers = WatchStory(listOf(rule(threads = listOf(CLUB))), ops).readers(CLUB)
        assertEquals(listOf(0, 1, 6), readers.indices.filter { readers[it].isNotEmpty() })
    }

    private companion object {
        /** A row that only its pills open. */
        const val NO_OP = 99
    }
}

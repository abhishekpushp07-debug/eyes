package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.SaveRig
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// The numbers are items and ops of the small stories written beside them.
@Suppress("MagicNumber")
internal class WatcherViewTest {
    private val night = StoryInstant(StoryDate(2020, 3, 2), StoryClock(1_320))

    private fun shown(
        rule: String = "lamp",
        thread: ThreadId = ONA_CHAT,
    ): Op = pill("watch.seen", "rule" to rule, "thread" to thread.value)

    /** The items he read, asked at the last item, which is the pill. */
    private fun WatchStory.read(at: Watching = at()): List<Int> =
        assertNotNull(at.seen(at.now)).let { seen -> (-1..at.now.inc()).filter { it in seen } }

    private fun lines(
        vararg rules: WatchRule,
        last: Op = shown(),
    ) = WatchStory(rules.toList(), listOf(inThread(ONA_CHAT)) + List(5) { say(ONA, "Line $it") } + last)

    @Test
    fun heReadWhatCameWhileHisWindowWasOpen() {
        val story = lines(rule(from = 2, until = 5))
        assertEquals(listOf(2, 3, 4), story.read())
        val seen = assertNotNull(story.at().seen(6))
        assertEquals(ONA_CHAT to 6, seen.thread to seen.total)
        assertFalse(99 in seen)
        assertEquals((1..6).toList(), lines(rule()).read())
        assertEquals(listOf(1, 2, 3, 4), lines(rule(from = 4, until = 5, past = true)).read())
        assertEquals(
            listOf(1, 2, 5, 6),
            lines(rule(until = 3), rule("desk", from = 5)).read(),
            "by either of his roads",
        )
        assertEquals(
            listOf(4, 5, 6),
            lines(rule("tab", TOVE), rule(from = 4)).read(),
            "what somebody else read is not his",
        )
    }

    @Test
    fun nothingCanBeOpenedBeforeThePillAndOnlyWhatThePillNames() {
        val story = lines(rule())
        for (seq in 0..5) for (pill in 0..6) assertNull(story.at(seq).seen(pill))
        assertNull(story.at().seen(5), "an ordinary message opens nothing")
        assertNull(lines(rule(), last = shown("tab")).at().seen(6))
        assertNull(lines(rule(), last = shown(thread = ThreadId("cellar"))).at().seen(6))
        assertEquals(0, assertNotNull(lines(rule(), last = shown(thread = TOVE_CHAT)).at().seen(6)).total)
    }

    @Test
    fun aDeletedMessageCountsAsReadOnlyWhenItWasThereBeforeHisEyes() {
        val rules = arrayOf(rule(from = 3, past = true))
        val gone =
            WatchStory(
                rules.toList(),
                lines(*rules).pack.ops.dropLast(1).toMutableList().also {
                    it[2] =
                        pill("msg.deleted")
                },
            )
        assertEquals(listOf(1, 3, 4, 5, 6), gone.read(), "he scrolled back and found it deleted, as the player does")
        val story = lines(*rules)
        assertEquals(listOf(1, 3, 4, 5, 6), story.read(story.deleting(ONA_CHAT, 2)))
        val watched = lines(rule(from = 2))
        assertEquals(
            listOf(2, 3, 4, 5, 6),
            watched.read(watched.deleting(ONA_CHAT, 2)),
            "he had read it by then",
        )
    }

    /** Three messages on the first evening, one on the second, and the row that gives him away. */
    private fun evenings(
        first: WatchRule?,
        second: WatchRule,
        look: (SaveRig, TitleSession) -> Unit,
    ) {
        val rows = List(3) { say(ONA, "Line $it", night + it.toLong()) }
        val then = WatchStory(emptyList(), listOf(inThread(ONA_CHAT)) + rows, direction = table(first)).pack
        val now = WatchStory(emptyList(), listOf(inThread(ONA_CHAT), say(ONA), shown()), direction = table(second)).pack
        twoEvenings(then, now) { session -> look(this, session) }
    }

    private fun table(rule: WatchRule?) =
        if (rule == null) emptyMap() else WatchTable.TABLE.run { mapOf(name to encode(WatchTable(listOf(rule)))) }

    /** The shoe and the key are from last night. A page that begins this evening would leave them out. */
    @Test
    fun whatHeReadOnEarlierEveningsStandsOnThePage() {
        for ((first, second, read) in listOf(
            Triple(rule(until = 3), rule(), listOf(1, 2)),
            Triple(rule(from = 2), rule(), listOf(2, 3)),
            Triple(rule(until = 3), rule(past = true), listOf(1, 2, 3)),
            Triple(null, rule(), emptyList()),
            Triple(null, rule(past = true), listOf(1, 2, 3)),
            Triple(rule("desk", TOVE), rule(), emptyList()),
        )) {
            evenings(first, second) { rig, session ->
                val frame = session.state.value
                val now = assertNotNull(Watch.seen(frame, 2))
                assertEquals(Triple(2, RASK, 2), Triple(now.episode, now.reader, now.total))
                val then = rig.wait { Watch.before(session, frame, 2) }.single()
                assertEquals(Triple(1, RASK, ONA_CHAT), Triple(then.episode, then.reader, then.thread))
                assertEquals(read, (0..9).filter { it in then }, "$first, $second")
                assertEquals(read.lastOrNull()?.let { night + it.dec().toLong() }, then.until)
                assertEquals(
                    emptyList(),
                    rig.wait { Watch.before(session, frame, 1) },
                    "an ordinary message opens nothing",
                )
                val over = frame.copy(playback = frame.playback.dec())
                assertEquals(emptyList(), rig.wait { Watch.before(session, over, 2) })
            }
        }
    }

    /** On the second evening he scrolled back. He never had what came after he was shut out of it, nor what was deleted before. */
    @Test
    fun scrollingUpReachesTheEveningBeforeAndNotTheRestOfItsOwn() {
        val rows = listOf(inThread(ONA_CHAT)) + List(3) { say(ONA, "Line $it", night + it.toLong()) }
        val deleted = rows.toMutableList().also { it[2] = pill("msg.deleted") }
        val last = listOf(inThread(ONA_CHAT), say(ONA), shown())
        val packs =
            listOf(deleted to null, rows to rule(until = 3, past = true), last to rule()).map { (ops, rule) ->
                WatchStory(emptyList(), ops, direction = table(rule)).pack
            }
        evenings(*packs.toTypedArray()) { session ->
            val then = wait { Watch.before(session, session.state.value, 2) }
            assertEquals(listOf(listOf(1, 3), listOf(1, 2)), then.map { seen -> (0..9).filter { it in seen } })
        }
    }

    @Test
    fun hisLastMinuteIsThatOfTheLastMessageHeRead() {
        val lines = List(3) { say(ONA, "Line $it", night + it.toLong()) }
        val until = { rule: WatchRule ->
            val story = WatchStory(listOf(rule), listOf(inThread(ONA_CHAT)) + lines + shown())
            assertNotNull(story.at().seen(4)).until
        }
        assertEquals(night + 1L, until(rule(until = 3)))
        assertEquals(night + 2L, until(rule()), "the row that gives him away is no message")
        assertNull(until(rule(from = 4)))
    }

    @Test
    fun whatIsStillHiddenIsNeitherReadNorCounted() {
        val cut = question("CUT" to listOf(say(PLAYER, "After")))
        val ops = listOf(inThread(ONA_CHAT), say(ONA), shown(), Op.Ask(0), say(ONA), say(ONA))
        val story = WatchStory(listOf(rule(given = "-CUT")), ops, listOf(cut)).play(Input.Choose(0, 0))
        val early = assertNotNull(story.at(2).seen(2))
        assertEquals(listOf(1, 2), (0..9).filter { it in early })
        assertEquals(2, early.total)
        val late = assertNotNull(story.at().seen(2))
        assertEquals(listOf(1, 2), (0..9).filter { it in late })
        assertEquals(5, late.total)
    }

    /** A row that speaks of a chat on another phone stays a row. That chat is not opened from here. */
    @Test
    fun aConversationOnAnotherPhoneIsNotOpened() {
        val ops = listOf(inThread(ONA_CHAT), say(ONA), shown(thread = TOVE_CHAT))
        assertNotNull(WatchStory(listOf(rule()), ops).at().seen(2))
        assertNull(WatchStory(listOf(rule()), ops, elsewhere = listOf(TOVE_CHAT)).at().seen(2))
    }
}

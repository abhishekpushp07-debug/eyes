package studio.engine.query

import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// The numbers are the three answers of one question.
@Suppress("MagicNumber")
internal class WordsOnTheWayTest {
    private val words = "The spare key is under the third stone."
    private val here = Target.Thread(TOVE_CHAT)
    private val text = Target.Thread(ONA_SMS)
    private val sent = Watch.OnTheWay(ONA_SMS, words)

    /** Asked in Tove's chat. The first answer goes there, the second to Ona's messages, the third to Tove's face. */
    private fun asked(
        vararg after: Op,
        before: List<Op> = emptyList(),
    ): WatchStory {
        val options =
            listOf(here, text, ContactTarget(TOVE)).mapIndexed { index, way ->
                OptionDef(
                    "Way",
                    result = ChoiceResult.RIGHT,
                    targets = listOf(way),
                    flags = listOf(FlagId("WAY$index")),
                )
            }
        val ops = before + listOf(inThread(TOVE_CHAT), say(TOVE, "Where is it?"))
        return WatchStory(
            emptyList(),
            ops + Op.Ask(0) + after,
            listOf(InteractionDef(Presentation.TOOL, "channel", Resolution.COMMIT, "Tell Tove", null, options)),
            direction = mapOf(ChannelWords.TABLE.run { name to encode(ChannelWords(mapOf(0 to words))) }),
        )
    }

    private fun WatchStory.sent(option: Int): Watch.OnTheWay? = play(Input.Choose(0, option)).frame().onTheWay()

    private fun message(
        thread: ThreadId = ONA_SMS,
        line: String = words,
    ): Array<Op> = arrayOf(inThread(thread), say(PLAYER, line))

    @Test
    fun theWordsAreOnTheirWayUntilTheyStandInTheConversation() {
        val story = asked(*message(), say(ONA, "Thanks"))
        assertNull(story.frame().onTheWay(), "nothing is chosen yet")
        assertEquals(sent, story.sent(1))
        assertNull(story.play(Input.Send).frame().onTheWay(), "they have arrived")
        assertEquals(Watch.OnTheWay(TOVE_CHAT, words), asked(*message(TOVE_CHAT)).sent(0))
    }

    @Test
    fun onlyTheChosenWayAndOnlyTheseWords() {
        assertNull(asked(*message()).sent(0), "another conversation than the one that was chosen")
        assertNull(asked(*message(line = "Never mind.")).sent(1))
        assertNull(asked(inThread(ONA_SMS), say(ONA, words)).sent(1), "she says it herself")
        assertNull(asked(*message(TOVE_CHAT)).sent(2), "told in person, and written all the same")
    }

    @Test
    fun wordsThatStandThereAlreadyAreAnOrdinaryMessage() {
        val earlier = message().toList()
        val story = asked(*message(), before = earlier)
        assertNull(story.play(Input.Send).sent(1))
    }

    @Test
    fun theWordsStayWhileOtherLinesAreStillArriving() {
        val story = asked(say(TOVE, "Well?"), *message()).play(Input.Choose(0, 1))
        val last = story.world.seq
        assertEquals(sent, story.frame().onTheWay())
        assertEquals(sent, story.frame(last.dec()).onTheWay())
        assertNull(story.frame().copy(status = SessionStatus.EPISODE_ENDED).onTheWay())
    }
}

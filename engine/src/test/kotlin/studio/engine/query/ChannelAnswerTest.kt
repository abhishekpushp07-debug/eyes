package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.laidOut
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.kernel.AppId
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ChannelAnswerTest {
    private val fixture = sample()
    private val words = "The spare key is under the third stone."
    private val here = Target.Thread(TOVE_CHAT)
    private val text = Target.Thread(ONA_SMS)
    private val face = ContactTarget(TOVE)

    /** Bound, but out of the player's reach: an old archive, a group he has not seen, and what is no conversation at all. */
    private val shut = listOf(OLD_CHAT, CLUB, ThreadId("cellar")).map(Target::Thread) + Target.App(AppId("chat"))

    @Test
    fun theSheetShowsTheWordsAndTheWaysAndNothingElse() =
        play(ask(here, text, face)) { frame ->
            val asked = assertNotNull(Watch.channel(frame))
            assertEquals(Watch.Channel(FIRST, words, persistentListOf(here, text, face)), asked)
            val prompt = assertNotNull(frame.interaction)
            assertEquals(listOf(NONE, NONE), listOf(prompt.options.size, prompt.hints))
            assertNull(prompt.patienceLeft)
            for (secret in listOf("WAY", "RIGHT", "Label")) assertFalse(secret in "$asked $prompt", secret)
        }

    @Test
    fun everyWayIsAnAnswer() {
        val ways = listOf(here, text, face)
        for ((option, way) in ways.withIndex()) {
            play(ask(*ways.toTypedArray())) { frame ->
                assertTrue(Watch.send(director, frame, way))
                advanceUntilIdle()
                val world = director.state.value.view.raw
                assertEquals(setOf(FlagId("WAY$option")), world.flags.filter { it.value.startsWith("WAY") }.toSet())
                assertNull(Watch.channel(director.state.value), "it was said")
                assertFalse(Watch.send(director, frame, way), "once is enough")
            }
        }
    }

    @Test
    fun anythingElseChangesNothingAndCountsAsNothing() {
        val foreign =
            listOf(Target.Thread(ONA_CHAT), ContactTarget(ONA), Target.Pick(FIRST), Target.Message(TOVE_CHAT, ""))
        play(ask(here, *shut.toTypedArray())) { frame ->
            assertEquals(persistentListOf<Target>(here), Watch.channel(frame)?.ways)
            for (way in foreign + shut) assertFalse(Watch.send(director, frame, way), "$way")
            advanceUntilIdle()
            assertSame(frame, director.state.value)
            assertTrue(Watch.send(director, frame, here), "the question still stands")
        }
    }

    @Test
    fun aGroupIsAWayOnceThePlayerHasSeenIt() {
        val group = Target.Thread(CLUB)
        play(ask(here, group, before = listOf(inThread(CLUB), say(ONA)))) { frame ->
            assertEquals(persistentListOf(here, group), Watch.channel(frame)?.ways)
        }
    }

    /** From this phone nobody writes into a chat that lies on another one. */
    @Test
    fun aChatOnAnotherPhoneIsNoWay() =
        play(ask(here, text, face), listOf(ONA_SMS)) { frame ->
            assertEquals(persistentListOf(here, face), Watch.channel(frame)?.ways)
            assertFalse(Watch.send(director, frame, text))
        }

    /** The places of a new kind of tool. The robot is the fourth, in ChannelMovesTest; the coach lives with the sheet. */
    @Test
    fun theKindIsKnownInEveryPlace() {
        assertTrue("channel" in ToolKinds.counted)
        assertFalse("channel" in ToolKinds.argued + ToolKinds.roaming)
        play(ask(here, *shut.toTypedArray())) { frame ->
            assertEquals(listOf(FIRST), director.localToolOptions(frame, MANY, NO_TIME).map { it.index })
            val early = frame.copy(view = RevealedWorld(frame.view.raw, frame.view.revealed.dec(), frame.view.pack))
            assertNull(Watch.channel(early), "not before the last line is on the screen")
        }
        play(ask(here, face, tool = "search")) { assertNull(Watch.channel(it)) }
        play(ask(here, face, bound = false)) { assertNull(Watch.channel(it), "without words it stays a list") }
    }

    private fun ask(
        vararg ways: Target,
        before: List<Op> = emptyList(),
        tool: String = "channel",
        bound: Boolean = true,
    ): EpisodePack {
        val options =
            ways.mapIndexed { index, way ->
                OptionDef(
                    "Label $index",
                    result = ChoiceResult.RIGHT,
                    targets = listOf(way),
                    flags = listOf(FlagId("WAY$index")),
                )
            }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Tell Tove", null, options)
        val ops = before + listOf(inThread(TOVE_CHAT), say(TOVE, "Where is it?"))
        val table = ChannelWords.TABLE.encode(ChannelWords(mapOf(FIRST to words)))
        val direction = if (bound) mapOf(ChannelWords.TABLE.name to table) else emptyMap()
        return EpisodePack(
            fixture.second.header,
            ops + Op.Ask(FIRST) + Op.Lock("End", true),
            listOf(question),
            direction = direction,
        )
    }

    private fun play(
        episode: EpisodePack,
        elsewhere: List<ThreadId> = emptyList(),
        look: SessionClock.(SessionState) -> Unit,
    ): Unit =
        (fixture.first.copy(cast = watchCast) to episode).laidOut(elsewhere).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            for (thread in listOf(CLUB, TOVE_CHAT)) time.perform(Intent.Focus(OpContext.InThread(thread)))
            time.look(time.director.state.value)
        }

    private companion object {
        const val FIRST = 0
        const val NONE = 0
        const val MANY = 9
        const val NO_TIME = 0L
    }
}

package studio.app.walk

import org.robolectric.annotation.Config
import studio.app.Disturbance
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.walk.hands.SearchHand
import studio.app.walk.hands.aside
import studio.app.walk.hands.confirm
import studio.app.walk.hands.offer
import studio.app.walk.hands.targets
import studio.engine.session.Intent
import studio.kernel.TitleId
import studio.script.model.LexKeys
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whatever takes him away, he holds what he held: the question that the phone has just asked him, and the last paper he may read. */
@Config(application = OpenQuestionWalkTest.App::class)
internal class OpenQuestionWalkTest : WalkCase() {
    @Test fun `question, the settings`() = thinksOver(settings)

    @Test fun `question, an hour in his pocket`() = thinksOver(pocket)

    @Test fun `paper, he reads on`() = readsTheLastPaper { player.settle(STILL) }

    @Test fun `paper, the settings`() = readsTheLastPaper(settings)

    @Test fun `paper, the library`() = readsTheLastPaper(library)

    @Test fun `paper, the app is ended`() = readsTheLastPaper(ended)

    @Test fun `paper, an hour in his pocket`() = readsTheLastPaper(pocket)

    @Test fun `over, the settings`() = hasPutItAway(settings)

    @Test fun `over, the library`() = hasPutItAway(library)

    @Test fun `over, the app is ended`() = hasPutItAway(ended)

    @Test fun `over, an hour in his pocket`() = hasPutItAway(pocket)

    /** The phone asks once more whether he means it, and he is not quick. */
    private fun thinksOver(away: Away) =
        until { stage ->
            object : Hand {
                override val answers = SearchHand.answers

                override fun play(
                    glass: Glass,
                    asked: Asked,
                ) {
                    val line = asked.targets.first() as? DetailTarget ?: return SearchHand.play(glass, asked)
                    val yes = asked.words.text(LexKeys.DECISION_CONFIRM)
                    glass.offer(asked, line)
                    assertNotNull(glass.button(yes), "The phone does not ask")
                    val left = asked.minutes()
                    stage.away()
                    glass.pause(READS)
                    assertEquals(left, asked.minutes(), "His time has run on")
                    assertNotNull(glass.button(yes), "He is no longer asked. He sees ${glass.seen()}")
                    glass.confirm(asked)
                    glass.pause(READS)
                    assertFalse(asked.waits, "The story has not heard him")
                    throw Enough()
                }
            }
        }

    /** The last minute of the strange phone went for the paper that lies open. It may be read to its end. */
    private fun readsTheLastPaper(away: Away) =
        withTheLastPaper { stage, glass, asked ->
            stage.away()
            glass.pause(READS)
            assertEquals(NOTHING, asked.minutes(), "The phone is gone. He sees ${glass.seen()}")
            assertTrue(glass.reads(), "The paper is gone. He sees ${glass.seen()}")
            glass.back()
            glass.pause(READS)
            assertNull(asked.minutes(), "He has put it away, and the phone is still his")
        }

    /** He has put the paper away. No road is a way to keep the phone. */
    private fun hasPutItAway(away: Away) =
        withTheLastPaper { stage, glass, asked ->
            stage.player.activity.onBackPressedDispatcher
                .onBackPressed()
            stage.player.settle(ONCE)
            assertEquals(NOTHING, asked.minutes(), "He had no moment to see why")
            stage.away()
            glass.pause(READS)
            assertNull(asked.minutes(), "The phone is over and still his. He sees ${glass.seen()}")
        }

    private fun withTheLastPaper(then: (WalkStage, Glass, Asked) -> Unit) =
        until { stage ->
            object : Hand {
                override val answers = SearchHand.answers

                override fun play(
                    glass: Glass,
                    asked: Asked,
                ) {
                    if (asked.targets.first() is DetailTarget) return SearchHand.play(glass, asked)
                    glass.aside(asked)
                    asked.open("files")
                    val papers = asked.files()
                    val name =
                        papers
                            .first { it.id.value == PAPER }
                            .details.name
                    glass.press(glass.find("the paper") { it.says(name) && Can.PRESS in it.can })
                    glass.pause(READS)
                    for (paper in papers) stage.player.look(Target.File(paper.id))
                    for (chat in asked.chats()) stage.player.look(Target.Thread(chat))
                    glass.pause(READS)
                    assertEquals(NOTHING, asked.minutes(), "His time is over")
                    assertTrue(glass.reads(), "The paper lies open")
                    then(stage, glass, asked)
                    throw Enough()
                }
            }
        }

    private fun SlicePlayer.look(thing: Target) = session.intent(Intent.Look(state.playback, thing))

    private fun Glass.reads() = shown.any { it.tells(WORDS) }

    private fun Glass.seen() = shown.flatMap { it.words }

    /** The first evening, up to the end of what [hand] has to show. */
    private fun until(hand: (WalkStage) -> Hand) {
        assertFailsWith<Enough> {
            stage { it.play(it.season().take(ONCE), Hands.standard.with(hand(it))) }
        }
    }

    private class Enough : RuntimeException()

    internal class App : WalkApp(TitleId("p58"))

    private companion object {
        const val STILL = 60
        const val ONCE = 1
        const val NOTHING = 0
        const val READS = 5_000L
        const val PAPER = "hire"
        const val WORDS = "by the hour"

        /** He comes back from the settings as a player does. */
        val settings: Away = {
            player.host.openPlayerSettings()
            player.settle(STILL)
            assertTrue(player.host.settingsVisible.value)
            player.activity.onBackPressedDispatcher.onBackPressed()
            player.settle(STILL)
            assertFalse(player.host.settingsVisible.value, "Back has not closed the settings")
        }
        val library: Away = {
            player.host.exit()
            player.advanceUntil("the library") { player.host.state.value is RootState.Hub }
            enter()
        }
        val ended: Away = { player.disturb(Disturbance.RECREATE) {} }
        val pocket: Away = { player.disturb(Disturbance.BACKGROUND_HOUR) {} }
    }
}

private typealias Away = WalkStage.() -> Unit

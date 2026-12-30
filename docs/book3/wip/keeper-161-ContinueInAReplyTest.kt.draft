package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals

private const val ASKED = "Which box do I open?"
private const val ONE = "Open the left box."
private const val OTHER = "Open the right box."

/**
 * He leaves the app while somebody waits for his answer, and the phone throws the app away (decision 161). He comes back through
 * the library and "Continue". He is asked again, sees what he can say and says it, without leaving the chat first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = ContinueInAReplyTest.App::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ContinueInAReplyTest {
    @get:Rule val frames = ActivityFrames()

    /** One line and one question in a chat of the test title. Nothing comes after it that could wake the page. */
    internal class App : FrameApp() {
        override fun source(): PackSource {
            val packs = TestPacks()
            return object : PackSource by packs {
                override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
                    packs.episode(key).map { asks(it) }
            }
        }

        private fun asks(base: EpisodePack): EpisodePack {
            val nell = ContactId("nell")
            val options =
                listOf(
                    ONE,
                    OTHER,
                ).map { OptionDef(it, outcome = listOf(Op.Say(nell, Body.Text("Then we know.")))) }
            val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Reply", null, options)
            val chat = OpContext.InThread(ThreadId("nell"))
            val ops = listOf(Op.Enter(chat), Op.Say(nell, Body.Text(ASKED)), Op.Ask(0), Op.Lock("Done", true))
            return EpisodePack(base.header, ops, listOf(question)).withHashes()
        }
    }

    private fun SlicePlayer.replies(): List<String> =
        nodes()
            .filter { it.action() != null }
            .flatMap { it.labels() }
            .filter { it == ONE || it == OTHER }
            .distinct()

    private fun SlicePlayer.isAsked(moment: String) {
        reachDecision()
        settle(A_SECOND)
        assertEquals(DirectorMode.IDLE, state.director.mode, moment)
        assertEquals(listOf(ONE, OTHER), replies(), moment)
    }

    /** Stopped first, as Android does it: that writes the save. What is left of the app is thrown away. */
    private fun SlicePlayer.isKilled() {
        owner.pause().stop()
        settle(A_SECOND)
        owner.destroy()
        settle(A_SECOND)
        owner = Robolectric.buildActivity(StudioActivity::class.java).setup()
    }

    /** The library offers him the story he is in. Where its title page opens first, that offers it once more. */
    private fun SlicePlayer.continues() =
        advanceUntil("the phone") {
            val inside = host.state.value is RootState.InTitle && host.title.value != null
            val button = nodes().lastOrNull { "Continue" in it.labels() && it.action() != null }
            if (!inside && button != null) press("Continue", button)
            inside
        }

    @Test
    fun whoComesBackIsAskedAgainAndCanAnswerWithoutLeavingTheChat() =
        SlicePlayer(frames, finger = true).use { player ->
            player.boot(MINI_ID)
            player.isAsked("before he leaves")
            player.isKilled()
            player.continues()
            player.isAsked("after Continue")
            player.tap("his answer", ONE)
            player.advanceUntil("the answer is taken") { player.state.committedInputs == 1 }
        }

    private companion object {
        const val A_SECOND = 63
    }
}

package studio.ui.phone.examine

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.engine.phone.examination
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.examine.ShutSample.Companion.INSIDE
import studio.ui.phone.examine.ShutSample.Companion.PAD
import studio.ui.phone.examine.ShutSample.Companion.QUESTION
import studio.ui.phone.examine.ShutSample.Companion.SECRET
import studio.ui.phone.settleShell
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.tapShell
import studio.ui.phone.withShellActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A phone in a bag that nobody has opened yet, in the real shell. Behind its glass lie four apps and a message that came in the bag. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Story minutes.
internal class ShutPhoneTest {
    @Test
    fun `chats, a conversation, messages, files and photos stay behind the glass, drawn and spoken`() {
        val pages = listOf("chat" to null, "chat" to chat.id, "messages" to sms.id, "files" to null, "photos" to null)
        for ((app, thread) in pages) {
            play(route = "app/$app", thread = thread) {
                silent("$app before the first touch")
                touch()
                assertTrue(PAD in view.shellText(), "One touch brings the pad")
                silent("$app under the pad")
                back()
                assertFalse(PAD in view.shellText())
                silent("$app after Back")
                back()
                silent("$app after a second Back")
            }
        }
    }

    @Test
    fun `the right code opens the phone at its home`() =
        play {
            touch()
            view.tapShell(PAD)
            settle()
            assertEquals(false, session.examination(state, title)?.locked)
            assertEquals(16, session.examination(state, title)?.left, "Nothing was opened but the phone")
            back() // The next question has been read.
            assertEquals(emptyList(), title.manifest.apps.map { it.label } - spoken().toSet())
            assertFalse(PAD in view.shellText())
        }

    @Test
    fun `a message that comes to a shut phone keeps nobody waiting and costs nothing`() =
        play(follow = true) {
            touch()
            assertTrue(PAD in view.shellText(), "The story went on to its question")
            back()
            assertTrue(spoken().any { "Jo. New message" in it }, "It lies there as a notice")
            silent("a message")
            touch()
            view.tapShell(PAD)
            settle()
            assertEquals(16, session.examination(state, title)?.left, "He has not opened the conversation")
        }

    private inner class Glass(
        val view: ComposeView,
        val time: VirtualDirector<TitleSession, SessionState>,
        val title: TitlePack,
        val back: () -> Unit,
    ) {
        val session get() = time.director
        val state get() = session.state.value

        fun settle() {
            repeat(3) {
                time.advanceUntilIdle()
                view.settleShell()
            }
        }

        fun back() {
            back.invoke()
            settle()
        }

        /** The glass itself, not the tape and not the question above it. */
        fun touch() {
            val glass = view.shellNodes().filter { SemanticsActions.OnClick in it.config }.map { it to spoken(it) }
            val node = glass.last { (_, said) -> said.none { "Item 4" in it || it == QUESTION } }.first
            assertTrue(checkNotNull(node.config[SemanticsActions.OnClick].action)())
            settle()
        }

        fun spoken() = view.shellNodes().flatMap(::spoken)

        private fun spoken(node: SemanticsNode) =
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }

        fun silent(where: String) {
            val leaks = listOf(SECRET, INSIDE, "Yours for an hour") + title.manifest.apps.map { it.label }
            assertEquals(emptyList(), spoken().filter { said -> leaks.any { it in said } }, where)
        }
    }

    private fun play(
        route: String = "app/chat",
        thread: ThreadId? = null,
        follow: Boolean = false,
        run: Glass.() -> Unit,
    ) {
        val sample = ShutSample(follow)
        val title = sample.title
        sample.session().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            for (step in listOf(Intent.Unlock(), Intent.Focus(group), Intent.Focus(null))) {
                session.intent(step)
                time.advanceUntilIdle()
            }
            session.intent(Intent.Route(route, thread, session.state.value.playback))
            time.advanceUntilIdle()
            val phone = sample.phone(time)
            withShellActivity({
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        examinedPhone(session, title) { StoryPhone(phone, { null }, {}, {}) }
                    }
                }
            }) { owner, view ->
                Glass(view, time, title) { owner.back() }.apply { settle() }.run()
            }
        }
    }

    private fun ActivityController<ComponentActivity>.back() = get().onBackPressedDispatcher.onBackPressed()
}

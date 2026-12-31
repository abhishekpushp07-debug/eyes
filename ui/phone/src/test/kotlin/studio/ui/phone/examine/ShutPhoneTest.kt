package studio.ui.phone.examine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.engine.phone.examination
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.examine.ShutSample.Companion.HIDDEN
import studio.ui.phone.examine.ShutSample.Companion.INSIDE
import studio.ui.phone.examine.ShutSample.Companion.PAD
import studio.ui.phone.outside.isStillUnknown
import studio.ui.phone.settleShell
import studio.ui.phone.shell.LocalPhoneSets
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
                assertEquals(emptyList(), composed, "Not a page was put together")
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
            // An app from outside has no place at home before its first word.
            val known = title.manifest.apps.filterNot(state::isStillUnknown)
            assertEquals(emptyList(), known.map { it.label } - spoken().toSet())
            assertFalse(PAD in view.shellText())
        }

    @Test
    fun `a message that comes to a shut phone keeps nobody waiting and costs nothing`() =
        play(follow = true) {
            touch()
            assertTrue(PAD in view.shellText(), "The story went on to its question")
            back()
            assertTrue("Jo. New message" in spoken(), "It lies there as a notice, and promises no chat")
            silent("a message")
            touch()
            view.tapShell(PAD)
            settle()
            assertEquals(16, session.examination(state, title)?.left, "He has not opened the conversation")
        }

    /** The story tells an hour that lies before, or none. The list behind the glass goes by what came last, and so does the glass. */
    @Test
    fun `what came last lies on top whatever hour it has`() {
        for (hour in listOf(ShutSample.at(535), null)) {
            play(follow = true, last = Op.Say(sender, Body.Text(HIDDEN), hour)) {
                touch()
                back()
                val lying = view.shellNodes().filter { node -> node.spoken().any { "New message" in it } }
                val said = lying.sortedBy { it.boundsInRoot.top }.flatMap { it.spoken() }
                assertEquals(listOf("Texts. New message", "Jo. New message"), said, "$hour")
                assertTrue("09:00" in spoken(), "The phone has its own hour")
            }
        }
    }

    /** The clock of that phone is the price of a mistake, and he sees it where he made the mistake. */
    @Test
    fun `a wrong code moves the hour on the glass`() =
        play {
            assertTrue("09:00" in spoken())
            touch()
            session.intent(Intent.Look(state.playback, Target.Text("0000")))
            settle()
            back()
            assertTrue("09:04" in spoken(), "${spoken()}")
        }

    /** Its owner chose that picture. It fills the glass up to both edges, as on every phone. */
    @Test
    fun `the wall of its owner lies behind the glass`() =
        play {
            val sheet = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(sheet))
            val row = listOf(EDGE, view.width / 2, view.width - EDGE).map { sheet.getPixel(it, view.height / 2) }
            assertEquals(1, row.distinct().size, "$row")
            assertTrue(row.first().run { Color.green(this) > Color.red(this) + 20 }, "It is the green of his wall")
        }

    /** The smallest glass, the largest letters, the tape and the question above it. What lies there is still whole. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun `in the largest letters the hour, the day and the notice stand whole on a small glass`() {
        val before = RuntimeEnvironment.getFontScale()
        RuntimeEnvironment.setFontScale(2f)
        try {
            play {
                touch()
                back()
                val lying =
                    listOf("09:00", "10 Feb 2024", "Jo. New message").map { said ->
                        view.shellNodes().single { said in it.spoken() }
                    }
                assertEquals(lying.map { it.size.height.toFloat() }, lying.map { it.boundsInRoot.height })
                val places = lying.map { it.boundsInRoot }
                assertTrue(places.zipWithNext().all { (above, below) -> above.bottom <= below.top }, "$places")
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private inner class Glass(
        val view: ComposeView,
        val time: VirtualDirector<TitleSession, SessionState>,
        val title: TitlePack,
        val composed: List<String>,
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

        fun touch() {
            view.touchGlass()
            settle()
        }

        fun spoken() = view.shellNodes().flatMap { it.spoken() }

        fun silent(where: String) {
            val leaks = listOf(HIDDEN, INSIDE, "Yours for an hour") + title.manifest.apps.map { it.label }
            assertEquals(emptyList(), spoken().filter { said -> leaks.any { it in said } }, where)
        }
    }

    private fun play(
        route: String = "app/chat",
        thread: ThreadId? = null,
        follow: Boolean = false,
        last: Op.Say? = null,
        run: Glass.() -> Unit,
    ) {
        val sample = ShutSample(follow, last = last)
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
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of("en"),
                        LocalPhoneSets provides { ShutSample.walls },
                    ) {
                        examinedPhone(session, title) { StoryPhone(phone, { null }, {}, {}) }
                    }
                }
            }) { owner, view ->
                Glass(view, time, title, sample.composed) { owner.back() }.apply { settle() }.run()
            }
        }
    }

    private fun ActivityController<ComponentActivity>.back() = get().onBackPressedDispatcher.onBackPressed()
}

/** Beside the case, whose edge is seen on the glass. */
private const val EDGE = 8

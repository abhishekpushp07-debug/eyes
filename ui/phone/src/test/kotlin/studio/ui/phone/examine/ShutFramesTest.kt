package studio.ui.phone.examine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.Words
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.examine.ShutSample.Companion.INSIDE
import studio.ui.phone.examine.ShutSample.Companion.PAD
import studio.ui.phone.examine.ShutSample.Companion.HIDDEN
import studio.ui.phone.settleShell
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.stepShell
import studio.ui.phone.withShellActivity
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * From the last frame of the player's own phone to the first of the strange one, and on to the opened one. The story
 * runs beside the screen like in the app, so a frame can fall between any two things that the screen hears of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ShutFramesTest {
    /** What stands on the screen. [OPEN] is a page, the home or a card of the strange phone. */
    private enum class Seen { NOTHING, OWN, GLASS, PAD, OPEN }

    @Test
    fun `no frame shows a page of the strange phone before its code, and the code changes the picture once`() =
        frames {
            tell(Intent.Unlock())
            press("Chats")
            tell(Intent.Focus(group))
            play()
            assertEquals(listOf(Seen.OWN, Seen.GLASS), seen - Seen.NOTHING)
            assertTrue("own" in sample.composed, "He came from a page of his own phone")
            view.touchGlass()
            play()
            assertEquals(Seen.PAD, seen.last())
            assertFalse("spare" in sample.composed, "Not even put together")
            seen.clear()
            press(PAD)
            play()
            assertEquals(listOf(Seen.PAD, Seen.OPEN), seen, "Not the glass once more, and no card over the pages")
        }

    @Test
    fun `the bar at the top belongs to the phone in the hand`() =
        frames {
            tell(Intent.Unlock())
            assertEquals(listOf("100%"), bar())
            play()
            view.touchGlass()
            play()
            press(PAD)
            play()
            back() // The card of the next question.
            play()
            assertEquals(listOf("North", "41%"), bar())
        }

    /** No glass comes in between, so it is the same bar that has to say something else. */
    @Test
    fun `the bar changes with a phone that has no lock`() =
        frames(locked = false) {
            tell(Intent.Unlock())
            assertEquals(listOf("100%"), bar())
            play()
            tell(Intent.Unlock()) // It was handed over with its glass dark.
            play()
            back() // The card of the first question.
            play()
            assertEquals(listOf("North", "41%"), bar())
        }

    /** The same apps lie elsewhere, as they do on anybody's phone. */
    @Test
    fun `the home belongs to the phone in the hand`() =
        frames(locked = false) {
            tell(Intent.Unlock())
            assertEquals("Messages" to "Chats", tiles().run { first() to last() })
            play()
            tell(Intent.Unlock()) // It was handed over with its glass dark.
            play()
            back() // The card of the first question.
            play()
            assertEquals(
                listOf("Photos", "Files"),
                tiles().run { listOf(firstOrNull(), lastOrNull()) },
                "${view.shellText()}",
            )
        }

    private class Frames(
        val view: ComposeView,
        val time: VirtualDirector<TitleSession, SessionState>,
        val sample: ShutSample,
        val back: () -> Unit,
    ) {
        val seen = mutableListOf<Seen>()
        private val session = time.director
        private var words = emptyList<String>()
        private var last = Seen.NOTHING

        fun bar() = view.shellText().filter { it == "North" || it.endsWith("%") }

        /** The apps on the home, as one reads them. */
        fun tiles() =
            view
                .shellNodes()
                .filter { SemanticsActions.OnClick in it.config }
                .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
                .flatMap { it.spoken() }
                .filter { name ->
                    sample.title.manifest.apps
                        .any { it.label == name }
                }

        fun play() = repeat(BEATS) { watch { time.advance(BEAT_MS) } }

        fun tell(intent: Intent) =
            watch {
                session.intent(intent)
                time.advance(NOW)
            }

        fun press(label: String) {
            view
                .shellNodes()
                .single { SemanticsActions.OnClick in it.config && label in it.spoken() }
                .press()
            watch {}
        }

        private fun watch(story: () -> Unit) {
            thread(block = story).join()
            view.stepShell {
                look()
                if (seen.lastOrNull() != last) seen += last
            }
        }

        private fun look() {
            val said = view.shellNodes().flatMap { it.spoken() }
            // A picture that nobody drew again is still the one it was, whatever the story knows by now.
            if (said == words) return
            words = said
            val own = Phones.inHand(session.state.value)?.phone?.value == "own" || said.any { "of own" in it }
            last =
                when {
                    PAD in said -> Seen.PAD
                    own -> Seen.OWN
                    said.any { line -> OPENED.any { it in line } } -> Seen.OPEN
                    said.any { "09:0" in it } -> Seen.GLASS
                    else -> Seen.NOTHING
                }
        }
    }

    private fun frames(
        locked: Boolean = true,
        run: Frames.() -> Unit,
    ) {
        val sample = ShutSample(locked = locked)
        val title = sample.title
        sample.session().use { time ->
            time.advanceUntilIdle()
            val phone = sample.phone(time)
            withShellActivity({
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        examinedPhone(time.director, title) { StoryPhone(phone, { null }, {}, {}) }
                    }
                }
            }) { owner, view ->
                view.settleShell()
                Frames(view, time, sample) { owner.get().onBackPressedDispatcher.onBackPressed() }.run()
            }
        }
    }

    private companion object {
        /** A page, a message, the home, the card of a question: none of them stands on a shut phone. */
        val OPENED = listOf(INSIDE, HIDDEN, "Work", "Photos", "unlock", "Where was he?")
        const val NOW = 0L
        const val BEATS = 100
        const val BEAT_MS = 100L
    }
}

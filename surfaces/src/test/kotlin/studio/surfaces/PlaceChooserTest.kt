@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Target
import studio.script.model.story.Statement
import studio.surfaces.statement.StatementActs
import studio.surfaces.statement.StatementPlugin
import studio.surfaces.statement.statementDesk
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceChooserTest {
    @Test
    fun aStatementIsWrittenWithTapsAlone() =
        write {
            assertEquals(listOf("On Monday I had the key.", "On Tuesday I had the key.", LEAVE), offers())
            pick("On Tuesday I had the key.")
            pick(LEAVE)
            pick("It was empty.")
            assertEquals(listOf("I knew.", LEAVE), offers())
            pick("I knew.")
            assertEquals(emptyList(), offers(), "nothing is left to write")
            assertEquals(listOf("On Tuesday I had the key.", "It was empty.", "I knew."), office.written)
            assertEquals("Line 2. Empty.", line(2))
        }

    @Test
    fun aStatementIsWrittenWithAKeyboardAlone() =
        write {
            for (words in listOf("On Monday I had the key.", "I opened the box.", LEAVE, "I knew.")) {
                val steps = generateSequence { press(KeyEvent.KEYCODE_TAB) }.take(FAR)
                assertTrue(focused() == words || steps.any { focused() == words }, "no way to '$words'")
                press(KeyEvent.KEYCODE_ENTER)
            }
            assertEquals(listOf("On Monday I had the key.", "I opened the box.", "I knew."), office.written)
        }

    /** The next sentences would lie under the same finger. */
    @Test
    fun aFingerThatTapsTwiceWritesOneLine() =
        write {
            pick("On Monday I had the key.")

            fun sleeping() =
                screen.initialNodes().filter { it.label in listOf("I opened the box.", LEAVE) }.map { it.sleeps }
            repeat(SECOND_TAP) {
                screen.advance(FRAME)
                assertEquals(listOf(true, true), sleeping(), "after $it frames")
            }
            screen.advance(WRITING)
            assertEquals(listOf(false, false), sleeping())
        }

    @Test
    fun aWrittenLineOpensAgainAndWhatHeTakesBackStaysStruck() =
        write {
            pick("On Monday I had the key.")
            pick("I opened the box.")
            touch(1)
            assertEquals(
                listOf("On Monday I had the key."),
                nodes().filter { it.chosen && it.label.isNotEmpty() }.map { it.label },
            )
            pick("On Tuesday I had the key.")
            assertEquals("Line 1. On Tuesday I had the key. Struck out: On Monday I had the key.", line(1))
            assertEquals(
                listOf("In it lay the list with all our names.", "It was empty.", LEAVE),
                offers(),
                "on to the next empty line",
            )
            touch(2)
            pick(BACK)
            assertEquals("Line 2. Struck out: I opened the box.", line(2))
        }

    /** The ink of the line he has written last is still wet. */
    @Test
    fun theLastLineCanBeTakenBackWithoutATrace() =
        write {
            pick("On Monday I had the key.")
            touch(1)
            pick(BACK)
            assertEquals("Line 1. Empty.", line(1))
            assertEquals(emptyList(), office.written)
        }

    @Test
    fun whoeverLeavesThePageFindsItAsItWas() =
        write {
            pick("On Monday I had the key.")
            pick(LEAVE)
            pick("It was empty.")
            val before = nodes().map { it.description to it.label }
            away = true
            assertEquals(emptyList(), offers())
            away = false
            assertEquals(before, nodes().map { it.description to it.label })
            plugin = StatementPlugin(office.session, office.cast, OtherWay)
            assertEquals(before, nodes().map { it.description to it.label }, "and after the phone was closed")
        }

    /** The line he was about to change waits for him, and not the next empty one. */
    @Test
    fun aLineHeHadOpenedAgainIsStillOpen() =
        write {
            pick("On Monday I had the key.")
            touch(1)
            assertEquals("Line 1. On Monday I had the key.", open())
            away = true
            nodes()
            away = false
            assertEquals("Line 1. On Monday I had the key.", open())
            assertEquals(listOf("On Monday I had the key.", "On Tuesday I had the key.", BACK), offers())
        }

    /** A message in his own words is no page, and a story without a form still asks its question. */
    @Test
    fun whatIsNoStatementIsAskedTheOtherWay() =
        write(statementForm.copy(kind = Statement.Kind.REPLY)) {
            assertEquals(listOf("Your statement."), nodes().map { it.label }.filter(String::isNotEmpty))
        }

    @Test
    fun theSentencesUnderTheThumb() =
        everyWay("statement-choose") {
            val words =
                arrayOf(
                    "I put it back before eight.",
                    "I never put it back, and I told nobody, because nobody asked me.",
                )
            statementDesk(struckPage, choice(3, *words), ready = true, StatementActs())
        }

    /** He has opened a line again: what stands there is in ink among the others. */
    @Test
    fun aWrittenLineIsOpen() =
        everyWay("statement-again") {
            val words = arrayOf("I never opened it.", "I opened the box.")
            statementDesk(struckPage.copy(open = 1), choice(1, *words, standing = 1), ready = true, StatementActs())
        }

    @Test
    fun theSentencesInHindi() =
        everyWay("statement-choose-hindi", HearingWords.HINDI) {
            val words =
                arrayOf(
                    "आठ बजे से पहले मैंने उसे वापस रख दिया।",
                    "मैंने उसे वापस नहीं रखा, और किसी को बताया भी नहीं, क्योंकि किसी ने पूछा नहीं।",
                )
            statementDesk(hindiPage, choice(3, *words), ready = true, StatementActs())
        }

    @Test
    fun theSentencesInHinglish() =
        everyWay("statement-choose-hinglish", HearingWords.HINGLISH) {
            val words = HearingWords.HINGLISH
            statementDesk(words.page(), words.choice(), ready = true, StatementActs())
        }

    private class Office(
        val office: StatementSession,
    ) {
        lateinit var screen: SpokenScreen
        lateinit var view: View
        lateinit var focus: FocusManager
        var plugin by mutableStateOf(StatementPlugin(office.session, office.cast, OtherWay))
        var away by mutableStateOf(false)

        fun nodes(): List<SemanticsNode> {
            screen.advance(WRITING)
            return screen.nodes()
        }

        fun pick(words: String) {
            nodes()
            screen.pick(words)
            office.settle()
        }

        fun touch(line: Int) = nodes().first { it.description.startsWith("Line $line.") }.activate()

        fun line(number: Int) = nodes().single { it.description.startsWith("Line $number.") }.description

        /** The one the pen stands over. */
        fun open() = nodes().single { it.chosen && it.description.isNotEmpty() }.description

        /** Everything under the page that can be tapped. */
        fun offers() = nodes().filter { it.clickable && it.label.isNotEmpty() }.map { it.label }

        fun focused() = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }?.label

        fun press(key: Int) {
            if (key == KeyEvent.KEYCODE_TAB) {
                focus.moveFocus(FocusDirection.Next)
                return
            }
            for (action in listOf(
                KeyEvent.ACTION_DOWN,
                KeyEvent.ACTION_UP,
            )) {
                view.dispatchKeyEvent(KeyEvent(action, key))
            }
            office.settle()
        }
    }

    private fun write(
        form: Statement = statementForm,
        play: Office.() -> Unit,
    ) = StatementSession(form).use { session ->
        val office = Office(session)
        val request = SurfaceRequest("statement", checkNotNull(session.state.interaction))
        spokenScreen({
            office.view = LocalView.current
            office.focus = LocalFocusManager.current
            CompositionLocalProvider(LocalInputModeManager provides Keyboard) {
                hearingDesk { if (!office.away) office.plugin.Surface(request, Nowhere) }
            }
        }) {
            office.screen = this
            nodes()
            office.play()
        }
    }

    /** Nothing takes the focus while a finger is on the glass. */
    private object Keyboard : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }

    /** The question as the phone asks it without a page. */
    private object OtherWay : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(request.interaction.prompt)
    }

    private object Nowhere : SurfaceHost<Target> {
        override fun submit(target: Target) = error("Nothing is signed yet")

        override fun choose(optionIndex: Int) = error("No list was open")

        override fun dismiss() = error("Nobody left")
    }

    private companion object {
        const val FRAME = 16L

        /** So many frames after the first tap the second one is over. */
        const val SECOND_TAP = 12
        const val WRITING = 260L
        const val FAR = 12
        val LEAVE = words("statement.none")
        val BACK = words("statement.back")
        val SemanticsNode.sleeps: Boolean get() = config.getOrNull(SemanticsProperties.Disabled) != null
        val SemanticsNode.chosen: Boolean get() = config.getOrNull(SemanticsProperties.Selected) == true
    }
}

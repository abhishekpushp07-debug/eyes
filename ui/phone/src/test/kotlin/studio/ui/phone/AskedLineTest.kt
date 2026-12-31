package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PictureFacts.Field
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.SheetAnswers
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private typealias Saved = Map<String, List<Any?>>

/** The phone has asked him about one line of a picture, and he is taken away before he has said yes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AskedLineTest {
    private val sent = mutableListOf<Field>()
    private var answers by mutableStateOf(asks(QUESTION))

    /** Null: the story does not listen. */
    private fun asks(name: String?) = SheetAnswers(name, { null }, if (name == null) null else sent::add)

    @Test
    fun hisYesIsStillAskedForAndHeard() {
        val left = asked()
        assertContains(left.values.flatten(), listOf(QUESTION, "made"), "Only names are written down")
        sheet(left) { view, _ ->
            assertTrue(view.asks())
            view.tapShell(CONFIRM)
            assertEquals(listOf(Field.MADE), sent.toList())
        }
    }

    @Test
    fun itWaitsUntilTheStoryListensAgain() {
        val left = asked()
        answers = asks(null)
        sheet(left) { view, _ ->
            assertTrue(!view.asks(), "Nobody would hear his yes")
            answers = asks(QUESTION)
            view.settleShell(LONG)
            assertTrue(view.asks())
        }
    }

    @Test
    fun anotherQuestionAndAnotherPictureHaveNothingToAsk() {
        for (other in listOf("1:gate", "0:tea")) {
            answers = asks(QUESTION)
            val left = asked()
            answers = asks(other)
            sheet(left) { view, _ -> assertTrue(!view.asks(), other) }
        }
    }

    @Test
    fun whatHeHasAnsweredOrTakenBackIsNotAskedAgain() {
        val answered =
            sheet(asked()) { view, _ ->
                view.tapShell(CONFIRM)
                view.settleShell(LONG)
            }
        sheet(answered) { view, _ -> assertTrue(!view.asks(), "He has said yes") }
        val back =
            sheet(asked()) { view, activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                view.settleShell(LONG)
                assertTrue(!view.asks())
            }
        sheet(back) { view, _ -> assertTrue(!view.asks(), "He has gone back") }
    }

    private fun asked(): Saved =
        sheet(null) { view, _ ->
            view.tapShell("Made")
            view.settleShell(LONG)
            assertTrue(view.asks())
        }

    private fun ComposeView.asks() = CONFIRM in shellText()

    /** One life of the app, from what the last one has [left]. */
    private fun sheet(
        left: Saved?,
        play: (ComposeView, ComponentActivity) -> Unit,
    ): Saved {
        val registry = SaveableStateRegistry(left) { true }
        var saved: Saved = emptyMap()
        withShellActivity({
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                StudioTheme(reduceMotion = true) { PictureSheetOnScreen(everyLine, answers) }
            }
        }) { activity, view ->
            view.settleShell(LONG)
            play(view, activity.get())
            saved = registry.performSave()
        }
        return saved
    }

    private companion object {
        const val QUESTION = "0:gate"
        const val CONFIRM = "Confirm"

        /** Longer than a double tap. */
        const val LONG = 30
    }
}

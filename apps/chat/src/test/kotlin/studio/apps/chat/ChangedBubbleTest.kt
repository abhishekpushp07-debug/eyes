package studio.apps.chat

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.timeline.MessageCast
import studio.apps.chat.timeline.Reworded
import studio.engine.edit.editedAt
import studio.engine.edit.sources
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The new words as the player meets them: in the bubble, in the sheet about it, aloud and among what he saved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of one evening.
internal class ChangedBubbleTest : ChangedThread() {
    @Test
    fun theMinuteOfTheChangeStandsInTheBubbleInTheSheetAndForTheEar() {
        val sent = StoryInstant(StoryDate(2030, 3, 14), StoryClock(23 * 60 + 47))
        val day = 24 * 60L
        val changes =
            listOf(
                sent + 5 to listOf("23:47 · Edited 23:52", "Edited at 23:52", "Edited at 23:52, 14 Mar 2030"),
                sent + 20 to listOf("23:47 · Edited 00:07", "Edited at 00:07", "Edited at 00:07, 15 Mar 2030"),
                sent + day to
                    listOf("23:47 · Edited 15 Mar 2030, 23:47") + List(2) { "Edited at 23:47, 15 Mar 2030" },
                null to List(3) { "Edited" },
            )
        for ((at, expected) in changes) {
            val (print, ear, sheet) = expected
            val said = at?.let { sent }
            play(chat, listOf(say(OLD).copy(at = said), edit(NEW).copy(at = at))) { time, chat ->
                time.until(2)
                val cast = MessageCast(chat.host, this.chat, player.id, Color.Blue)
                val change =
                    time.director.state.value.view
                        .editedAt(context)
                        .values
                        .single()
                assertEquals(print, cast.input(time.shown().single(), true, edit = Reworded(change)).meta)
                chat.shown { view ->
                    assertEquals("$NEW\n$ear", view.messageNode(NEW).chatLabel())
                    SemanticDriver(view).hold(NEW)
                    SemanticDriver(view).tap("Message info")
                    view.settleChat(SETTLED)
                    view.layoutChat()
                    val told = view.chatTexts().filter { it.startsWith("Sent ") || it.startsWith("Edited") }
                    assertEquals(listOfNotNull(said?.let { "Sent 14 Mar 2030 · 23:47" }, sheet), told)
                }
            }
        }
    }

    @Test
    fun itIsSavedWithItsLastWordsAndOnlyOnce() {
        for (before in listOf(false, true)) {
            play(chat, listOf(say(OLD), edit(NEW))) { time, chat ->
                time.until(1)
                val first = time.shown().single().seq
                if (before) time.director.intent(Intent.Play(Input.SavePin(context.id, first)))
                time.until(2)
                val lines =
                    time.director.state.value.view
                        .sources(context, first)
                chat.shown { view ->
                    repeat(2) {
                        SemanticDriver(view).hold(NEW)
                        SemanticDriver(view).tap(base.words.text(LexKeys.LIVE_MENU_SAVE, "evidence" to evidence))
                        time.advance(0)
                        view.settleChat(SETTLED)
                    }
                }
                val saved =
                    runBlocking {
                        chat.host.session.pins
                            .first()
                            .saved
                    }
                assertEquals(listOf(if (before) lines.first() else lines.last()), saved.map { it.seq })
                assertEquals(2, lines.size)
                val links = this.chat.chatLinks(time.director.state.value.view)
                val target = MessageTarget(context.id, first.toLong())
                assertNotNull(runBlocking { links.savedLine(target, chat.host.session, lines) }, "found again: $saved")
            }
        }
    }
}

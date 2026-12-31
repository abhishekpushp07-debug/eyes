package studio.app.book3

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.app.reopen
import studio.app.sliceNodes
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Walk
import studio.app.walk.WalkApp
import studio.app.walk.WalkCase
import studio.app.walk.WalkStage
import studio.app.walk.await
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.OpContext
import studio.ui.testkit.audit.readAloud
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * He holds the second phone, half a sentence is typed, and Android ends the app. When he comes back, tonight or tomorrow, it is
 * the same phone with the same words in the same chat, somebody who does not see it is told first whose it is, and the hour
 * ends as if nothing had been. The walk compares every answer with the engine, so nothing is lost and nothing is told twice.
 */
@Config(application = BackTomorrowTest.App::class, qualifiers = "w360dp-h640dp-mdpi")
internal class BackTomorrowTest : WalkCase() {
    internal class App : WalkApp(TitleId("three"))

    /** After a night he stands before the phone as he would find it on a table: locked, with the last that came. */
    @Test
    fun tomorrowHeTakesUpTheSamePhone() =
        back(kept = false, NIGHT) { events ->
            assertTrue(player.state.restoredRecap != null)
            val heard = player.root.readAloud()
            assertEquals(LINE, heard.first())
            assertTrue(heard.any { LAST in it }, "$heard")
            assertFalse(heard.any { HIS in it }, "What he was about to say stands on the lock: $heard")
            val reader = player.root.sliceNodes().single { it.config.getOrNull(SemanticsProperties.Focused) == true }
            assertEquals(listOf(LINE), reader.config.getOrNull(SemanticsProperties.ContentDescription))
            assertEquals(emptyList(), events.panes(), "The line is read where the reader stands, and not once more")
            glass.press(
                glass.await("the way back into the chat") {
                    shown.firstOrNull {
                        Can.PRESS in it.can &&
                            it.tells("opens chat")
                    }
                },
            )
            player.settle(FRAMES)
            hisSentenceWaits()
        }

    @Test
    fun inAMinuteHeGoesOnWithTheSameSentence() = back(kept = false, MOMENT) { stillThere(it) }

    @Test
    fun inAMinuteAsTheSystemBringsItBackHeGoesOnToo() = back(kept = true, MOMENT) { stillThere(it) }

    private fun WalkStage.stillThere(events: List<AccessibilityEvent>) {
        hisSentenceWaits()
        assertEquals(listOf(LINE), events.panes())
    }

    /** Whole, in its chat, and he can send it. */
    private fun WalkStage.hisSentenceWaits() {
        val now = player.state
        assertFalse(now.director.locked)
        assertEquals(CHAT, now.director.focus)
        val heard = player.root.readAloud()
        for (part in listOf("Ash", LAST, HIS, "Send")) assertTrue(heard.any { part in it }, "No $part in $heard")
    }

    private fun back(
        kept: Boolean,
        away: Duration,
        check: WalkStage.(List<AccessibilityEvent>) -> Unit,
    ) = stage { stage ->
        stage.enter()
        val glass =
            Broken(stage.glass, { stage.player.state.isHalfTyped() }) {
                listen()
                val before = manager.sentAccessibilityEvents.size
                stage.player.reopen(kept, away)
                stage.enter()
                stage.player.settle(FRAMES)
                assertEquals(KIT, Phones.inHand(stage.player.state)?.phone)
                stage.check(manager.sentAccessibilityEvents.drop(before))
            }
        Walk(glass, stage.words) { stage.player.session }.play(stage.season().first())
        assertTrue(glass.broken)
    }

    private fun SessionState.isHalfTyped(): Boolean {
        val line = director.composing
        return Phones.inHand(this)?.phone == KIT && line?.context == CHAT && line.typedGraphemes in HALF..<HIS.length
    }

    /** What is said of a page that has come up, and by whom: the window of the app says its own name. */
    private fun List<AccessibilityEvent>.panes() =
        filter {
            it.contentChangeTypes and AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED != NONE
        }.flatMap { it.text }.map { "$it" }

    private val manager
        get() = shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))

    private fun listen() =
        manager.run {
            val service = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
            setEnabledAccessibilityServiceList(listOf(service))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }

    /** The same glass, and once, where [there] says so, his life comes between. */
    private class Broken(
        private val glass: Glass,
        private val there: () -> Boolean,
        private val away: () -> Unit,
    ) : Glass by glass {
        var broken = false
            private set

        override fun pause(ms: Long) {
            glass.pause(ms)
            if (broken || !there()) return
            broken = true
            away()
        }
    }

    private companion object {
        val NIGHT: Duration = Duration.parse("PT20H")
        val MOMENT: Duration = Duration.parse("PT1M")
        val KIT = PhoneId("kit")
        val CHAT = OpContext.InThread(ThreadId("kit-ash"))

        /** So Kit is saved on Ash's phone, which he held before. */
        const val LINE = "This is Kit from the shop's phone. It is 09:11."
        const val LAST = "Look in the blue box."
        const val HIS = "It is empty."
        const val HALF = 4
        const val NONE = 0
        const val FRAMES = 160
    }
}

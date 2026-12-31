package studio.app.book3

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.app.reopen
import studio.app.walk.Glass
import studio.app.walk.Walk
import studio.app.walk.WalkApp
import studio.app.walk.WalkCase
import studio.app.walk.WalkStage
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.OpContext
import studio.ui.testkit.audit.readAloud
import java.time.Duration
import kotlin.test.assertEquals

/**
 * He holds the second phone, half a sentence is typed, and Android ends the app. When he comes back, tonight or tomorrow, it is
 * the same phone with the same words in the same chat, somebody who does not see it is told first whose it is, and the hour
 * ends as if nothing had been.
 */
@Config(application = BackTomorrowTest.App::class, qualifiers = "w360dp-h640dp-mdpi")
internal class BackTomorrowTest : WalkCase() {
    internal class App : WalkApp(TitleId("three"))

    @Test
    fun tomorrowWithTheDiscAlone() = back(kept = false, Duration.ofHours(20))

    @Test
    fun inAMinuteWithTheDiscAlone() = back(kept = false, Duration.ofMinutes(1))

    @Test
    fun inAMinuteAsTheSystemBringsItBack() = back(kept = true, Duration.ofMinutes(1))

    private fun back(
        kept: Boolean,
        away: Duration,
    ) {
        listen()
        stage { stage ->
            stage.enter()
            val glass = Broken(stage.glass, { stage.player.state.isHalfTyped() }) { stage.goesAndComes(kept, away) }
            Walk(glass, stage.words) { stage.player.session }.play(stage.season().first())
            assertEquals(true, glass.broken)
        }
    }

    private fun WalkStage.goesAndComes(
        kept: Boolean,
        away: Duration,
    ) {
        tell("BEFORE")
        val seen = manager.sentAccessibilityEvents.size
        player.reopen(kept, away)
        enter()
        repeat(MOMENTS) {
            player.settle(MOMENT)
            tell("AFTER $it")
        }
        manager.sentAccessibilityEvents.drop(seen).filter { it.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED || it.contentChangeTypes > 1 }.forEach {
            println("EVENT ${it.eventType} ${it.className} ${it.text} ${it.contentDescription} ${it.contentChangeTypes}")
        }
    }

    private fun WalkStage.tell(at: String) {
        val now = player.state
        println(
            "$at ${Phones.inHand(now)?.phone} ${now.director.mode} ${now.director.composing} ready ${now.director.ready != null} focus ${now.director.focus} " +
                "recap ${now.director.recap?.page} ${now.restoredRecap != null} locked ${now.director.locked}",
        )
        println("$at SAID ${player.root.readAloud()}")
    }

    private fun SessionState.isHalfTyped(): Boolean {
        val line = director.composing
        return Phones.inHand(this)?.phone == KIT && line?.context == CHAT && line.typedGraphemes >= HALF
    }

    private val manager
        get() =
            shadowOf(
                RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java),
            )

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
        val KIT = PhoneId("kit")
        val CHAT = OpContext.InThread(ThreadId("kit-ash"))
        const val HALF = 4
        const val MOMENTS = 4
        const val MOMENT = 40
    }
}

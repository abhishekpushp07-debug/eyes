package studio.app.walk

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import studio.sim.walk.Road

/** Phase 52 on the real screens: one hour on three phones, every change of hands taken with the finger. */
@Config(application = ThreePhonesWalkTest.App::class)
internal class ThreePhonesWalkTest : WalkCase() {
    @Test fun `the hour on three phones goes as the engine says`() =
        stage { it.play(it.season(), atStop = listOf(WalkSave(it.player))) }

    @Test fun `somebody who is wrong first ends the same hour`() =
        stage(HeldPhone("wrong first")) { it.play(it.season(Road.WrongFirst)) }

    @Test fun `somebody who only hears the phones takes each of them up`() =
        stage(HeldPhone("read aloud", spoken = true)) { it.play(it.season()) }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `a small phone with large letters`() =
        stage(HeldPhone("small and large", large = true)) { it.play(it.season()) }

    @Test
    @Config(qualifiers = SMALLEST)
    fun `the smallest phone with the largest letters`() =
        stage(HeldPhone("smallest and largest", letters = LARGEST)) { it.play(it.season()) }

    @Test
    @Config(qualifiers = SMALLEST)
    fun `the smallest phone with the largest letters, read aloud`() =
        stage(HeldPhone("smallest, largest, read aloud", letters = LARGEST, spoken = true)) { it.play(it.season()) }

    @Test
    fun `the phone's own reader is switched on the whole evening`() {
        val reader = shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
        val speaks = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        reader.setEnabledAccessibilityServiceList(listOf(speaks))
        reader.setEnabled(true)
        reader.setTouchExplorationEnabled(true)
        stage(HeldPhone("reader on", spoken = true)) { it.play(it.season()) }
    }

    private companion object {
        const val SMALLEST = "w360dp-h568dp-mdpi"
        const val LARGEST = 2f
    }

    internal class App : WalkApp(TitleId("three"))
}

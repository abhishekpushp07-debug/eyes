package studio.ui.hub

import kotlin.test.*

/** JVM capture inputs only. Rendering and comparison belong to the Android SHOT host. */
class LiveShotsTest {
    private enum class Scene { Cards, Explanation, Waiting, Lock, Tonight, Settings }
    private enum class Theme { Light, Dark }
    private enum class Device(val fontScale: Float) { PhoneTall(1f), PhoneSmall(1.3f) }
    private data class Input(val scene: Scene, val theme: Theme, val device: Device)

    @Test fun twentyFourCaptureInputs() {
        val inputs = Scene.entries.flatMap { scene ->
            Theme.entries.flatMap { theme -> Device.entries.map { Input(scene, theme, it) } }
        }
        assertEquals(24, inputs.distinct().size)
        for (input in inputs) with(LiveScenes()) {
            assertEquals(if (input.device == Device.PhoneSmall) 1.3f else 1f, input.device.fontScale)
            when (input.scene) {
                Scene.Cards -> assertEquals(2, cards().buttons.size)
                Scene.Explanation -> {
                    cards().buttons.first().select()
                    assertNotNull(explanation)
                }
                Scene.Waiting, Scene.Lock -> {
                    restore(copies.first())
                    val panel = assertNotNull(waiting())
                    if (input.scene == Scene.Lock) {
                        assertTrue(panel.phone.click())
                        assertContains(assertNotNull(between()).description, panel.dayAndHour)
                    }
                }
                Scene.Tonight -> {
                    tonight()
                    elapsed = 300
                    assertEquals(2, tonight().actions.size)
                }
                Scene.Settings -> assertNotNull(section().storyHours)
            }
            assertEquals(0, requests)
            assertEquals(0, reveals)
        }
    }
}

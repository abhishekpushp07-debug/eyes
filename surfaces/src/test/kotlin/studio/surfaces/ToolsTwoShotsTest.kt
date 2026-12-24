package studio.surfaces

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.compare.ImagePoint
import studio.ui.testkit.ShotConfig

/** The notebook and card views use the same profiles in their owning modules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolsTwoShotsTest {
    @Test
    fun firstLayoutIncludesTheRevealedConversation() {
        InspectorComparison().checkFirstFrame()
    }

    @Test
    fun questionAndConfirmedSpot() {
        val phone = InspectorComparison()
        for (profile in profiles) {
            phone.capture(profile, null)
            phone.capture(profile, ImagePoint(X, Y))
            phone.captureAward(profile)
        }
    }

    @Test
    fun pickAndBoardProfiles() {
        for (profile in profiles.drop(BASE_PROFILES)) {
            toolShot("compare-pick-true", profile) { pickSample(true) }
            for (mode in BoardMode.entries) {
                toolShot("cross-${mode.name.lowercase()}", profile) { boardSample(mode) }
            }
        }
    }

    private companion object {
        const val BASE_PROFILES = 1
        const val X = 0.65f
        const val Y = 0.5f
        val profiles =
            listOf(
                ShotConfig.PhoneTall,
                ShotConfig.PhoneTall.copy(dark = true),
                ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT),
            )
    }
}

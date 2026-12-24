package studio.ui.kit

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.gallery.GallerySample
import studio.ui.kit.gallery.GallerySamples

/** Measure both touch targets in every interactive gallery sample. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GalleryTouchTest {
    @Test
    fun allInteractiveSamplesKeepBothTargetsAtLeastFortyEightDp() {
        for (sample in GallerySample.entries) {
            assertKitTouchTargets(expected = clicks(sample)) {
                StudioTheme { GallerySamples(sample) }
            }
        }
    }

    private fun clicks(sample: GallerySample): Int =
        when (sample) {
            GallerySample.CHAT, GallerySample.NOTICES -> SINGLE_ACTION

            GallerySample.SHEET, GallerySample.DIALOG -> TWO_ACTIONS

            GallerySample.BUTTONS, GallerySample.CHOICES -> BUTTONS

            GallerySample.MOTION -> MOTION_ROWS

            GallerySample.CONTACTS, GallerySample.LAYOUT, GallerySample.ICONS,
            GallerySample.COLOURS, GallerySample.TYPE, GallerySample.HAPTICS, GallerySample.SOUNDS,
            -> NO_ACTIONS
        }

    private companion object {
        const val NO_ACTIONS = 0
        const val SINGLE_ACTION = 1
        const val TWO_ACTIONS = 2
        const val BUTTONS = 3
        const val MOTION_ROWS = 10
    }
}

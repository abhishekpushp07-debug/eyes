package studio.ui.kit

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.gallery.GallerySample
import studio.ui.kit.gallery.GallerySamples

/** Verify the actual gallery rather than assuming that every control used the spacing modifier. */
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
            GallerySample.CHAT, GallerySample.NOTICES -> 1
            GallerySample.SHEET, GallerySample.DIALOG -> 2
            GallerySample.BUTTONS, GallerySample.CHOICES -> BUTTONS
            GallerySample.MOTION -> MOTION_ROWS
            GallerySample.CONTACTS, GallerySample.LAYOUT, GallerySample.ICONS,
            GallerySample.COLOURS, GallerySample.TYPE, GallerySample.HAPTICS, GallerySample.SOUNDS,
            -> 0
        }

    private companion object {
        const val BUTTONS = 3
        const val MOTION_ROWS = 10
    }
}

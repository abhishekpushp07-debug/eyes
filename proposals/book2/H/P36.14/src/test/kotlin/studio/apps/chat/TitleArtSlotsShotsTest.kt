package studio.apps.chat

import org.junit.Test
import studio.apps.chat.media.TitleArtSlots
import studio.apps.chat.media.TitleArtSlots.Rect

/** Synthetic drawing inputs for the host. No screenshots are generated. */
class TitleArtSlotsShotsTest {
    @Test fun listAndHeaderUseTheSameCircleAtDifferentSizes() {
        for (side in listOf(48.0, 80.0)) {
            val first = 0.5 / side
            check(!TitleArtSlots.insideAvatar(first, first))
            check(!TitleArtSlots.insideAvatar(1 - first, 1 - first))
            check(TitleArtSlots.insideAvatar(0.5, first))
            check(TitleArtSlots.insideAvatar(1.0, 0.5))
            check(TitleArtSlots.insideAvatar(0.5, 0.5))
        }
    }

    @Test fun wallpaperLeavesTheBandBetweenClockAndIcons() {
        val clock = Rect(0.25, 0.0, 0.75, 0.25)
        val icons = Rect(0.0, 0.75, 1.0, 1.0)
        check(TitleArtSlots.wallpaper(clock, icons) == Rect(0.0, 0.25, 1.0, 0.75))
    }

    @Test fun hubFollowsTheTitleAcrossLayoutDirections() {
        check(TitleArtSlots.hub(Rect(0.0, 0.25, 0.4, 0.75)) == Rect(0.4, 0.0, 1.0, 1.0))
        check(TitleArtSlots.hub(Rect(0.6, 0.25, 1.0, 0.75)) == Rect(0.0, 0.0, 0.6, 1.0))
    }
}

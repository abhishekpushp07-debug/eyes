package studio.apps.chat

import java.io.File
import org.junit.Test
import studio.apps.chat.media.TitleArtSlots
import studio.apps.chat.media.TitleArtSlots.Avatar
import studio.apps.chat.media.TitleArtSlots.Preset
import studio.apps.chat.media.TitleArtSlots.Rect

class TitleArtSlotsTest {
    @Test fun avatarReportsTheExceededLimit() {
        val slot = Preset.AVATAR
        check(slot.error(512, 512, 60_000) == null)
        check(slot.error(513, 513, 60_000) == "avatar maximum side 512 px")
        check(slot.error(512, 512, 60_001) == "avatar maximum 60 KB (60000 bytes)")
        check(slot.error(512, 511, 1) == "avatar expected square")
    }

    @Test fun absentAvatarDelegatesToExistingInitialsOnlyOnFallback() {
        for (id in listOf(null, "", "  ")) {
            check(TitleArtSlots.avatar(id) { "X\u0301Z" } == Avatar.Initials("X\u0301Z"))
        }
        check(TitleArtSlots.avatar("a") { error("unexpected fallback") } == Avatar.Picture("a"))
    }

    @Test fun wallpaperRejectsLandscapeAndSquareStills() {
        val slot = Preset.WALLPAPER
        check(slot.error(720, 1440, 300_000) == null)
        check(slot.error(720, 1441, 1) == "wallpaper maximum side 1440 px")
        check(slot.error(720, 1440, 300_001) == "wallpaper maximum 300 KB (300000 bytes)")
        check(slot.error(2, 2, 1) == "wallpaper expected tall")
        check(slot.error(2, 1, 1) == "wallpaper expected tall")
    }

    @Test fun coverAndBannerShareTheWideLimit() {
        for (slot in listOf(Preset.COVER, Preset.BANNER)) {
            check(slot.error(1600, 900, 250_000) == null)
            check(slot.error(1601, 900, 1) == "${slot.name.lowercase()} maximum side 1600 px")
            check(slot.error(1600, 900, 250_001) == "${slot.name.lowercase()} maximum 250 KB (250000 bytes)")
            check(slot.error(2, 2, 1) != null && slot.error(1, 2, 1) != null)
        }
    }

    @Test fun nonPositiveAndOversizedMeasurementsAreInvalid() {
        for (slot in Preset.entries) {
            check(slot.error(0, 0, 1) != null && slot.error(-1, -1, 1) != null)
            check(slot.error(Int.MAX_VALUE, Int.MAX_VALUE, 1) != null)
        }
        for (bytes in listOf(-1L, 0L, Long.MAX_VALUE)) check(Preset.AVATAR.error(1, 1, bytes) != null)
    }

    @Test fun intakeFileMatchesEveryPreset() {
        val expected = Preset.entries.joinToString("\n\n") {
            """
                [${it.name.lowercase()}]
                shape = "${it.shape.name.lowercase()}"
                max_side_px = ${it.maxSidePx}
                max_bytes = ${it.maxBytes}
            """.trimIndent()
        }
        check(File("proposals/book2/H/P36.14/tools/art/presets.toml").readText().trim() == expected)
    }

    @Test fun masksCanCoverTheWholeImageOrLeaveOnlyASideStrip() {
        val top = Rect(0.0, 0.0, 1.0, 0.5)
        val bottom = Rect(0.0, 0.5, 1.0, 1.0)
        check(TitleArtSlots.wallpaper(top, bottom) == null)
        check(TitleArtSlots.hub(Rect(0.0, 0.0, 1.0, 1.0)) == null)
        val clear = TitleArtSlots.wallpaper(top.copy(right = 0.75), bottom.copy(right = 0.75))
        check(clear == Rect(0.75, 0.0, 1.0, 1.0))
    }

    @Test fun invalidHostBoundsAreRejected() {
        for (left in listOf(-0.1, 1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            check(runCatching { Rect(left, 0.0, 1.0, 1.0) }.exceptionOrNull() is IllegalArgumentException)
        }
        check(!TitleArtSlots.insideAvatar(Double.NaN, 0.5))
        check(!TitleArtSlots.insideAvatar(-Double.MIN_VALUE, 0.5))
        check(!TitleArtSlots.insideAvatar(0.5, -Double.MIN_VALUE))
    }
}

package studio.apps.chat

import studio.apps.chat.media.ImagePoint
import studio.apps.chat.media.MediaA11y
import studio.apps.chat.media.PictureRegion
import studio.apps.chat.media.RegionChoice
import studio.apps.chat.media.RegionShape
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.VoiceAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MediaA11yTest {
    @Test
    fun explicitAltWinsAndBlankOrMissingAltUsesOnlySenderAndTime() {
        assertEquals("A lamp", MediaA11y.photo("A lamp", "Name", "13.20"))
        for (alt in listOf(null, "", "  ")) {
            assertEquals("Photo from Name, 13.20", MediaA11y.photo(alt, "Name", "13.20"))
        }
    }

    @Test
    fun labelledRegionsAreSelectableOnlyInAnActiveComparison() {
        val first = PictureRegion("one", RegionShape.Circle(ImagePoint.Origin, RADIUS), "First")
        val regions = listOf(first, first.copy(id = "two", altLabel = null), first.copy(id = "three", altLabel = " "))
        assertTrue(MediaA11y.choices(false, regions).isEmpty())
        assertEquals(listOf(RegionChoice("one", "First")), MediaA11y.choices(true, regions))
    }

    @Test
    fun transcriptRemainsAvailableWithoutAudio() {
        val note = Transcript("A transcript")
        assertEquals(listOf(VoiceAction.TRANSCRIPT), MediaA11y.voice(false, false, note))
        assertEquals(
            listOf(VoiceAction.PLAY, VoiceAction.SEEK, VoiceAction.TRANSCRIPT),
            MediaA11y.voice(true, false, note),
        )
        assertEquals(
            listOf(VoiceAction.PAUSE, VoiceAction.SEEK),
            MediaA11y.voice(true, true, Transcript(null)),
        )
    }

    private companion object {
        const val RADIUS = 0.1f
    }
}

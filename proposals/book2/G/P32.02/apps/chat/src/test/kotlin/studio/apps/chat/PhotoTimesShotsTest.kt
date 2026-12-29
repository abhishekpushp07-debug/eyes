package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.apps.chat.media.PhotoTimes
import studio.kernel.StoryInstant

/** JVM panel content for the two requested captures. No Android pixels are checked here. */
internal class PhotoTimesShotsTest {
    private val words = PhotoTimes.Words("Prise", "Envoi", "Appareil", "Aucune donnée de prise de vue")
    private val sent = StoryInstant(0)

    @Test fun withCapture() {
        val panel = PhotoTimes(7, sent, words, PhotoTimes.Art("23 h 58", "A")) { "00 h 00" }
        assertEquals(
            listOf("Prise" to "23 h 58", "Envoi" to "00 h 00", "Appareil" to "A"),
            panel.rows.map { it.label to it.value },
        )
    }

    @Test fun withoutCapture() {
        val panel = PhotoTimes(7, sent, words) { "00 h 00" }
        assertEquals(
            listOf(words.noCapture to null, "Envoi" to "00 h 00"),
            panel.rows.map { it.label to it.value },
        )
    }
}

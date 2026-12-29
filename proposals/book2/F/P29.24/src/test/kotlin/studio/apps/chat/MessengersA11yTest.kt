package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.chat.MessengersA11y.Decision
import studio.apps.chat.MessengersA11y.Speech
import studio.apps.chat.list.Receipt
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.apps.chat.media.WaitingPhoto.Input
import studio.engine.query.OptionView

@Suppress("MagicNumber")
class MessengersA11yTest {
    private val words = Speech("Closes at 08:15", "Half left", "One fifth left")
    private val labels = listOf("First", "Second", "Third")
    private val rows = labels.mapIndexed { i, label -> OptionView(i, label, tried = false) }
    private val results = mutableListOf<Decision>()

    private fun question(total: Long = 100) =
        MessengersA11y(total, rows, "Let the time pass", words) { results.add(it) }

    @Test fun eachOptionRemainsAnOrdinaryActionIncludingZero() {
        for (index in labels.indices) {
            val wait = question()
            assertEquals(labels, wait.options.map { it.label })
            assertTrue(wait.options[index].invoke())
            assertFalse(wait.letTimePass.invoke())
            assertFalse(wait.onTimeout())
        }
        assertEquals(labels.indices.map { Decision.Choose(it) }, results)
    }

    @Test fun deliberateSilenceResolvesImmediatelyExactlyAsClockExpiry() {
        val manual = question()
        assertEquals("Let the time pass", manual.letTimePass.label)
        assertTrue(manual.letTimePass.invoke())
        assertFalse(manual.options.first().invoke())
        assertFalse(manual.onTimeout())
        manual.progress(20) { error("late speech") }
        val automatic = question()
        automatic.progress(0) { error("expired speech") }
        assertFalse(automatic.options.first().invoke())
        assertTrue(automatic.onTimeout())
        assertFalse(automatic.letTimePass.invoke())
        assertEquals(listOf(Decision.Timeout, Decision.Timeout), results)
    }

    @Test fun aFullWaitAnnouncesOnlyThreeTimesAcrossRepeatedViewsAndRestores() {
        val heard = mutableListOf<Pair<Int, String>>()
        var wait = question()
        for (left in 100 downTo 0) {
            wait.progress(left.toLong()) { heard.add(left to it) }
            val old = wait
            wait = checkNotNull(old.rebind { results.add(it) })
            assertNull(old.rebind { error("revived") })
            assertFalse(old.options[0].invoke())
            assertFalse(old.letTimePass.invoke())
            old.progress(1) { error("retired speech") }
            wait.progress(left.toLong()) { error("repeat") }
            wait.progress(100) { error("stale") }
        }
        assertEquals(listOf(100 to words.openingWithCloseTime, 50 to words.half, 20 to words.lastFifth), heard)
        assertTrue(wait.onTimeout())
        assertEquals(listOf(Decision.Timeout), results)
    }

    @Test fun aDelayedFrameCrossesBothThresholdsWithoutRoundingEarly() {
        val heard = mutableListOf<String>()
        val wait = question(101)
        wait.progress(101) { heard.add(it) }
        wait.progress(51) { error("early") }
        wait.progress(19) { heard.add(it) }
        assertEquals(listOf(words.openingWithCloseTime, words.half, words.lastFifth), heard)
    }

    @Test fun answeringDuringAnAnnouncementCancelsFurtherSpeechAndOldActions() {
        val wait = question()
        wait.progress(100) {}
        wait.progress(10) {
            assertEquals(words.half, it)
            assertTrue(wait.letTimePass.invoke())
        }
        assertNull(wait.rebind { error("revived") })
        assertEquals(listOf(Decision.Timeout), results)
    }

    @Test fun maskedGroupsKeepWholeUnicodeDigitsAndSpeakTheMaskOnce() {
        val sender = MessengersA11y.number("+١٢ 𝟘𝟛 ×× 45∗∗", "hidden")
        assertEquals("١ ٢, 𝟘 𝟛, hidden, 4 5, hidden", sender)
    }

    @Test fun maskedNumberClosedButtonAndTickWordsUseOnlyDisplayData() {
        val sender = MessengersA11y.number("+12 (•••) 34-XX", "hidden")
        assertEquals("1 2, hidden, 3 4, hidden", sender)
        for (glass in listOf(true, false)) {
            val photo = WaitingPhoto(WaitingPhoto.MediaOpen(10, 20, 5))
            fun button() = MessengersA11y.closedPhoto(
                photo.bubble(glass, "1 MB", "Open"), sender, { "Unopened photo from $it" },
            ) { Effect.ACT_MEDIA_OPEN in photo.handle(Input.TAP, 3) }
            assertNull(button())
            photo.handle(Input.ARRIVE, 0)
            val closed = checkNotNull(button())
            assertEquals("Unopened photo from $sender", closed.label)
            assertTrue(closed.invoke())
            assertFalse(closed.invoke())
            assertNull(button())
        }
        assertEquals(listOf("Sent", "Delivered", "Read"), Receipt.entries.map {
            MessengersA11y.tick(it, "Sent", "Delivered", "Read")
        })
    }
}

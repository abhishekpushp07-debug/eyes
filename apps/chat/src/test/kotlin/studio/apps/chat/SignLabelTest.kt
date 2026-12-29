package studio.apps.chat

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.apps.chat.thread.PresenceLine
import studio.apps.chat.thread.SIGN_AFTER_MS
import studio.apps.chat.thread.afterTheMessage
import studio.apps.chat.thread.presenceLine
import kotlin.test.Test
import kotlin.test.assertEquals

// Widths are counted in letters here.
@Suppress("MagicNumber")
@OptIn(ExperimentalCoroutinesApi::class)
internal class SignLabelTest {
    private fun line(
        text: String,
        hers: Boolean,
        signed: Boolean = true,
    ): PresenceLine = presenceLine(text, "online", hers, signed)

    @Test
    fun withoutASignTheHeaderSaysWhatItAlwaysSaid() {
        for ((text, hers) in listOf("online" to true, "typing…" to true, "last seen 18.24" to false, "" to false)) {
            assertEquals(PresenceLine(text), line(text, hers, signed = false))
        }
    }

    @Test
    fun theWordStandsTwiceWhileSheIsHereHerself() {
        val twice = PresenceLine("online  online", "online, online", "online, online", "online  online")
        assertEquals(twice, line("online", hers = true))
    }

    @Test
    fun herTypingHidesOnlyHerOwnWordAndIsNotReadOutAgain() {
        val typing = line("typing…", hers = true)
        assertEquals("typing…  online", typing.shown)
        assertEquals("typing…, online", typing.spoken)
        assertEquals(line("online", hers = true).announced, typing.announced)
    }

    @Test
    fun aNarrowHeaderShortensHerWordButNeverDropsTheSecond() {
        val typing = line("typing…", hers = true)
        assertEquals("typing…  online", typing.beside(15, String::length))
        assertEquals("online  online", typing.beside(14, String::length))
        assertEquals(null, typing.beside(13, String::length))
    }

    @Test
    fun whileSheIsAwayTheAccountIsOnlineOnce() {
        for (text in listOf("last seen 18.24", "")) {
            assertEquals(PresenceLine("online", announced = "online"), line(text, hers = false))
        }
    }

    @Test
    fun itComesAfterTheMessageAndGoesWithTheNextItem() =
        runTest {
            val sign = MutableStateFlow(false)
            val seen = mutableListOf<Pair<Long, Boolean>>()
            backgroundScope.launch { sign.afterTheMessage().collect { seen += testScheduler.currentTime to it } }
            runCurrent()
            sign.value = true
            advanceTimeBy(SIGN_AFTER_MS)
            assertEquals(listOf(0L to false), seen)
            runCurrent()
            assertEquals(SIGN_AFTER_MS to true, seen.last())
            sign.value = false
            runCurrent()
            assertEquals(SIGN_AFTER_MS to false, seen.last())
        }

    @Test
    fun anAnswerFasterThanTheSignLeavesNoFlash() =
        runTest {
            val sign = MutableStateFlow(false)
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch { sign.afterTheMessage().collect(seen::add) }
            runCurrent()
            sign.value = true
            advanceTimeBy(SIGN_AFTER_MS.dec())
            sign.value = false
            advanceTimeBy(SIGN_AFTER_MS)
            runCurrent()
            assertEquals(listOf(false, false), seen)
        }
}

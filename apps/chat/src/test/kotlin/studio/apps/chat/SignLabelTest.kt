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
        assertEquals("online online", typing.beside(13, String::length))
        assertEquals(null, typing.beside(12, String::length))
    }

    @Test
    fun whileSheIsAwayTheAccountIsOnlineOnce() {
        for (text in listOf("last seen 18.24", "")) {
            assertEquals(PresenceLine("online", announced = "online"), line(text, hers = false))
        }
    }

    /** What the header shows and when, while the message with a sign goes through [messages], one each time step. */
    private fun shown(
        vararg messages: Int?,
        stepMs: Long = 1_000L,
    ): List<Pair<Long, Boolean>> {
        val seen = mutableListOf<Pair<Long, Boolean>>()
        runTest {
            val sign = MutableStateFlow(messages.first())
            backgroundScope.launch { sign.afterTheMessage().collect { seen += testScheduler.currentTime to it } }
            runCurrent()
            for (message in messages.drop(1)) {
                advanceTimeBy(stepMs)
                sign.value = message
                runCurrent()
            }
            advanceTimeBy(stepMs)
        }
        return seen
    }

    @Test
    fun itComesAfterTheMessageAndGoesWithTheNextItem() {
        assertEquals(240L, SIGN_AFTER_MS)
        val steps = listOf(0L to false, 1_000L to false, 1_240L to true, 2_000L to false)
        assertEquals(steps, shown(null, 4, null))
    }

    @Test
    fun aSecondMessageHasItsOwnWord() {
        val steps = listOf(0L to false, 1_000L to false, 1_240L to true, 2_000L to false, 2_240L to true)
        assertEquals(steps, shown(null, 4, 5))
    }

    @Test
    fun aSignThatStoodBeforeTheConversationWasOpenedIsThereAtOnce() {
        assertEquals(listOf(0L to true, 1_000L to false), shown(4, null))
    }

    @Test
    fun anAnswerFasterThanTheSignLeavesNoFlash() {
        assertEquals(emptyList(), shown(null, 4, null, stepMs = SIGN_AFTER_MS.dec()).filter { it.second })
    }
}

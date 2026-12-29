package studio.apps.chat

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.apps.chat.thread.PresenceLine
import studio.apps.chat.thread.SIGN_AFTER_MS
import studio.apps.chat.thread.SIGN_STAYS_MS
import studio.apps.chat.thread.SignNow
import studio.apps.chat.thread.SignPhase
import studio.apps.chat.thread.afterTheAnswer
import studio.apps.chat.thread.afterTheMessage
import studio.apps.chat.thread.presenceLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Widths are counted in letters here.
@Suppress("MagicNumber")
@OptIn(ExperimentalCoroutinesApi::class)
internal class SignLabelTest {
    private fun line(
        text: String,
        hers: Boolean,
        signed: Boolean = true,
    ): PresenceLine = presenceLine(text, "online", "online, and online again", hers, signed)

    @Test
    fun withoutASignTheHeaderSaysWhatItAlwaysSaid() {
        for ((text, hers) in listOf("online" to true, "typing…" to true, "last seen 18.24" to false, "" to false)) {
            assertEquals(PresenceLine(text), line(text, hers, signed = false))
        }
    }

    @Test
    fun theWordStandsTwiceWhileSheIsHereHerself() {
        val twice = PresenceLine("online  online", "online, and online again", "online  online")
        assertEquals(twice, line("online", hers = true))
    }

    @Test
    fun herTypingHidesOnlyHerOwnWord() {
        val typing = line("typing…", hers = true)
        assertEquals("typing…  online", typing.shown)
        assertEquals("typing…, online", typing.spoken)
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
            assertEquals(PresenceLine("online"), line(text, hers = false))
        }
    }

    /** One change of the story, and how long after the start it comes. */
    private class At(
        val ms: Long,
        val now: SignNow,
    )

    private val sent = SignNow(4, SignPhase.STANDS)
    private val answered = SignNow(4, SignPhase.PASSED)
    private val shut = SignNow(null, SignPhase.SHUT)

    /** When the word, or the voice, comes and goes, while the story takes these [steps]. */
    private fun changes(
        vararg steps: At,
        of: Flow<SignNow>.(() -> Long) -> Flow<Boolean> = Flow<SignNow>::afterTheMessage,
    ): List<Pair<Long, Boolean>> {
        val seen = mutableListOf<Pair<Long, Boolean>>()
        runTest {
            val sign = MutableStateFlow(steps.first().now)
            backgroundScope.launch { sign.of { testScheduler.currentTime }.collect { seen += currentTime to it } }
            runCurrent()
            for (step in steps.drop(1)) {
                advanceTimeBy(step.ms - currentTime)
                sign.value = step.now
                runCurrent()
            }
            advanceTimeBy(20_000L)
        }
        return seen
    }

    private fun voice(vararg steps: At): List<Pair<Long, Boolean>> = changes(*steps, of = Flow<SignNow>::afterTheAnswer)

    @Test
    fun aFastAnswerLeavesTheWordItsFourSeconds() {
        assertEquals(listOf(240L, 4_000L), listOf(SIGN_AFTER_MS, SIGN_STAYS_MS))
        val steps = listOf(0L to false, 1_240L to true, 5_240L to false)
        assertEquals(steps, changes(At(0, shut), At(1_000, sent), At(2_240, answered)))
        assertEquals(steps, changes(At(0, shut), At(1_000, sent), At(1_100, answered)), "faster than the word itself")
        assertEquals(steps, changes(At(0, shut), At(1_000, answered)), "in the same frame")
    }

    @Test
    fun aWordThatStoodItsTimeGoesWithTheAnswer() {
        val steps = listOf(0L to false, 1_240L to true, 9_000L to false)
        assertEquals(steps, changes(At(0, shut), At(1_000, sent), At(9_000, answered)))
    }

    @Test
    fun whenTheWindowShutsTheWordGoesAtOnce() {
        val steps = listOf(0L to false, 1_240L to true, 1_500L to false)
        assertEquals(steps, changes(At(0, shut), At(1_000, sent), At(1_500, shut)))
        assertEquals(
            steps,
            changes(At(0, shut), At(1_000, sent), At(1_400, answered), At(1_500, shut)),
            "after an answer",
        )
        assertEquals(listOf(0L to false), changes(At(0, shut), At(1_000, sent), At(1_100, shut)))
        val again = steps + listOf(3_240L to true)
        assertEquals(again, changes(At(0, shut), At(1_000, sent), At(1_500, shut), At(3_000, sent)), "opened once more")
    }

    @Test
    fun aSecondMessageHasItsOwnWordButTakesNothingFromTheFirst() {
        val next = SignNow(5, SignPhase.STANDS)
        val late = listOf(0L to false, 1_240L to true, 6_000L to false, 6_240L to true)
        assertEquals(late, changes(At(0, shut), At(1_000, sent), At(6_000, next)))
        val early = listOf(0L to false, 1_240L to true, 6_240L to false)
        assertEquals(
            early,
            changes(At(0, shut), At(1_000, sent), At(2_000, next), At(2_500, next.copy(phase = SignPhase.PASSED))),
        )
    }

    @Test
    fun aSignThatStoodBeforeTheConversationWasOpenedIsThereAtOnce() {
        assertEquals(listOf(0L to true, 4_000L to false), changes(At(0, sent), At(1_000, answered)))
    }

    @Test
    fun theVoiceWaitsUntilHerAnswerHasBeenRead() {
        // Her answer is read out one second after it came. Without one the voice comes when the word has stood its time.
        assertEquals(listOf(3_240L, 5_240L), listOf(At(2_000, answered), At(8_000, answered)).map { spoken(it) })
        assertEquals(6_240L, spoken(At(5_000, answered)), "the word itself has gone by then")
        assertEquals(null, spoken(At(2_000, shut)))
        assertEquals(null, spoken(At(2_000, answered), At(2_500, shut)))
    }

    private fun spoken(vararg after: At): Long? {
        val said = voice(At(0, shut), At(1_000, sent), *after).filter { it.second }
        assertTrue(said.size <= 1, "once for one message")
        return said.firstOrNull()?.first
    }

    @Test
    fun whoeverWritesFastHearsItAllTheSame() {
        val steps = (0..5).map { At(1_000L + it * 1_000L, SignNow(it, SignPhase.STANDS)) }.toTypedArray()
        assertEquals(5_240L, voice(At(0, shut), *steps).first { it.second }.first)
    }
}

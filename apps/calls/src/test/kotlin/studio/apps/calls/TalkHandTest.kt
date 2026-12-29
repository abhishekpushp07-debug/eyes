package studio.apps.calls

import studio.engine.query.OptionView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TalkHandTest {
    private val sent = mutableListOf<TalkAct>()
    private val felt = mutableListOf<String>()
    private var answer: (Boolean) -> Unit = {}
    private val hand =
        TalkHand(felt::add) { act, done ->
            sent += act
            answer = done
        }
    private val line = Turn.Say(FIVE, "On the porch.")
    private val question =
        Turn.Choose(
            FIRST,
            listOf(OptionView(FIRST, "He never picks up.", false), OptionView(NEXT, "Good night.", false)),
        )

    @Test
    fun aLineIsSaidOnceWithOneTapAndTheNextOneNeedsItsOwn() {
        hand.turn(line)
        hand.wake()
        repeat(FIVE) { hand.say() }
        assertEquals(listOf<TalkAct>(TalkAct.Say), sent)
        assertTrue(hand.face.value.given)
        hand.turn(line.copy(after = FIVE.inc()))
        assertFalse(hand.face.value.given)
        hand.wake()
        hand.say()
        assertEquals(listOf<TalkAct>(TalkAct.Say, TalkAct.Say), sent)
        assertEquals(listOf("soft", "soft"), felt)
    }

    @Test
    fun aTapThatWasMeantForHerLastLineAnswersNothing() {
        hand.goOn()
        hand.turn(question)
        hand.choose(FIRST)
        hand.goOn()
        assertEquals(listOf<TalkAct>(TalkAct.GoOn), sent)
        hand.wake()
        hand.choose(NEXT.inc())
        hand.say()
        assertEquals(listOf<TalkAct>(TalkAct.GoOn), sent)
        hand.choose(NEXT)
        hand.choose(FIRST)
        assertEquals(listOf(TalkAct.GoOn, TalkAct.Choose(FIRST, NEXT)), sent)
    }

    @Test
    fun whatTheStoryRefusesCanBeGivenAgain() {
        hand.turn(question)
        hand.wake()
        hand.choose(FIRST)
        answer(false)
        hand.choose(NEXT)
        assertEquals(listOf<TalkAct>(TalkAct.Choose(FIRST, FIRST), TalkAct.Choose(FIRST, NEXT)), sent)
    }

    @Test
    fun endHangsUpOnlyWhereTheStoryLetsHimAndTheOtherKeysNever() {
        hand.turn(question)
        hand.wake()
        for (key in CallKey.entries) hand.press(key)
        assertEquals(emptyList(), sent)
        assertEquals(TalkHand.Refusal(CallKey.End, CallKey.entries.size), hand.face.value.refused)
        assertEquals(setOf("reject"), felt.toSet())
        hand.turn(question.copy(hangUp = question.options.last()))
        hand.wake()
        hand.press(CallKey.End)
        assertEquals(listOf<TalkAct>(TalkAct.Choose(FIRST, NEXT)), sent)
    }

    @Test
    fun theClockLandsOnItsTimeAndALapseSlowsDown() {
        val spoken = TalkTime(FROM_MS, TO_MS, OVER_MS)
        assertEquals(listOf(FROM_MS, MIDDLE_MS, TO_MS, TO_MS), HALVES.map(spoken::at))
        val lapse = spoken.copy(lapse = true)
        assertTrue(lapse.at(OVER_MS / HALF) > MIDDLE_MS)
        assertEquals(TO_MS, lapse.at(OVER_MS))
    }

    private companion object {
        const val FIRST = 0
        const val NEXT = 1
        const val FIVE = 5
        const val HALF = 2
        const val FROM_MS = 10_000L
        const val MIDDLE_MS = 15_000L
        const val TO_MS = 20_000L
        const val OVER_MS = 4_000L
        val HALVES = listOf(OVER_MS - OVER_MS, OVER_MS / HALF, OVER_MS, OVER_MS + OVER_MS)
    }
}

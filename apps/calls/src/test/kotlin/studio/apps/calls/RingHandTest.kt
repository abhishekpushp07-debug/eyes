package studio.apps.calls

import studio.engine.query.OptionView
import studio.script.model.CallRole
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RingHandTest {
    private val sent = mutableListOf<RingAct>()
    private val felt = mutableListOf<String>()
    private var accepts = true
    private val hand =
        RingHand(felt::add) { act, done ->
            sent += act
            done(accepts)
        }
    private val answer = option(CallRole.Answer)
    private val decline = option(CallRole.Decline)
    private val late = option(CallRole.Message)
    private val busy = option(CallRole.Message, "Later")
    private val all = RingOffer(QUESTION, answer, decline, listOf(late, busy))

    private fun awake(offer: RingOffer) = hand.apply { offer(offer) }.apply { wake() }

    @Test
    fun eachRoleSendsItsOneChoiceAndTheRingIsTakenOnce() {
        val ways =
            listOf<Pair<RingAct, RingHand.() -> Unit>>(
                answer to { press(CallRole.Answer) },
                decline to { press(CallRole.Decline) },
                busy to {
                    press(CallRole.Message)
                    say(busy)
                },
            )
        for ((index, way) in ways.withIndex()) {
            awake(all.copy(question = index))
            way.second(hand)
            hand.press(CallRole.Answer)
            hand.press(CallRole.Decline)
            hand.press(CallRole.Message)
            hand.say(late)
            letGo(ANSWER, STILL)
            assertEquals(listOf(way.first), sent)
            assertEquals(RingHand.Face(taken = way.first.role), hand.face.value)
            sent.clear()
        }
        assertEquals(listOf("confirm", "soft", "soft"), felt)
    }

    @Test
    fun whatTheStoryDoesNotOfferSendsNothingAndSaysSoEachTime() {
        awake(RingOffer())
        for (role in listOf(CallRole.Answer, CallRole.Decline, CallRole.Message)) {
            repeat(TWICE) { hand.press(role) }
            assertEquals(
                role,
                hand.face.value.refused
                    ?.role,
            )
        }
        letGo(ANSWER, STILL)
        hand.press(CallRole.RingOut)
        hand.say(late)
        assertEquals(emptyList(), sent)
        assertEquals(emptyList(), hand.face.value.lines)
        assertNull(hand.face.value.taken)
        assertEquals(setOf("reject"), felt.toSet())
        assertEquals(
            felt.size,
            hand.face.value.refused
                ?.times,
        )
    }

    @Test
    fun aTapThatWasMeantForTheChatTakesNothing() {
        hand.offer(all)
        hand.press(CallRole.Decline)
        hand.grip()
        hand.wake()
        assertEquals(STILL, hand.drag(DECLINE))
        hand.release(DECLINE, STILL)
        assertEquals(emptyList<Any>(), sent + felt)
        hand.press(CallRole.Decline)
        assertEquals(listOf(decline), sent)
    }

    @Test
    fun theHandleClicksOnceWhereItMayBeLetGoAndGivesOnlyALittleWhereNothingIs() {
        awake(all.copy(decline = null))
        hand.grip()
        assertEquals(listOf(NOT_YET, ENOUGH, ANSWER, ANSWER), listOf(NOT_YET, ENOUGH, ANSWER, FAR).map(hand::drag))
        assertEquals(listOf("tick"), felt)
        assertTrue(hand.drag(DECLINE) > -NOT_YET)
        assertEquals(listOf("tick"), felt)
        letGo(NOT_YET, STILL)
        assertEquals(emptyList(), sent)
        letGo(NOT_YET, FLICK)
        assertEquals(listOf(answer), sent)
        assertEquals(ANSWER, hand.rest)
    }

    private fun letGo(
        place: Float,
        speed: Float,
    ) {
        hand.grip()
        hand.release(place, speed)
    }

    @Test
    fun aFlickBackTakesTheDecisionBack() {
        awake(all)
        letGo(ENOUGH, -FLICK)
        letGo(-ENOUGH, FLICK * FLICK)
        assertEquals(emptyList(), sent)
        assertEquals(STILL, hand.rest)
    }

    @Test
    fun aRefusedInputFreesTheHandAndSoDoesANewRingOfTheSamePerson() {
        accepts = false
        awake(all)
        hand.press(CallRole.Answer)
        assertEquals(RingHand.Face(), hand.face.value)
        accepts = true
        hand.press(CallRole.Decline)
        hand.offer(RingOffer(answer = RingAct(CallRole.Answer)))
        assertEquals(CallRole.Decline, hand.face.value.taken)
        hand.offer(all.copy(question = QUESTION.inc()))
        hand.press(CallRole.Answer)
        assertEquals(listOf(answer, decline, answer), sent)
    }

    @Test
    fun theSheetClosesWhenItsLinesAreGone() {
        awake(all)
        hand.press(CallRole.Message)
        assertEquals(listOf(late, busy), hand.face.value.lines)
        hand.offer(all.copy(answer = null))
        assertEquals(listOf(late, busy), hand.face.value.lines)
        hand.offer(RingOffer())
        assertEquals(emptyList(), hand.face.value.lines)
    }

    @Test
    fun threeDotsFillOneAfterAnotherAndNeverLieAboutTheTime() {
        val fuse = RingFuse.of(RING_MS, RING_MS)
        assertEquals("0 0 0", dots(fuse.after(NO_MS)))
        assertEquals("100 50 0", dots(fuse.after(HALF_MS)))
        assertEquals("100 0 0", dots(fuse.after(HALF_MS), whole = true))
        assertEquals("100 100 100", dots(fuse.after(RING_MS + HALF_MS), whole = true))
        assertEquals("100 50 0", dots(RingFuse.of(RING_MS, HALF_MS).copy(leftMs = null).after(RING_MS)))
        assertEquals("100 100 100", dots(RingFuse.of(NO_MS, NO_MS).spent))
    }

    private fun dots(
        spent: Float,
        whole: Boolean = false,
    ) = (FIRST until RingFuse.DOTS).joinToString(" ") { "${(RingFuse.dot(it, spent, whole) * PERCENT).roundToInt()}" }

    private fun option(
        role: CallRole,
        label: String = role.name,
    ) = RingAct(role, OptionView(role.ordinal, label, tried = false))

    private companion object {
        const val QUESTION = 7
        const val ANSWER = 1f
        const val DECLINE = -1f
        const val STILL = 0f
        const val NOT_YET = 0.5f
        const val ENOUGH = 0.6f
        const val FAR = 1.4f
        const val FLICK = 4f
        const val TWICE = 2
        const val FIRST = 0
        const val PERCENT = 100
        const val NO_MS = 0L
        const val HALF_MS = 9_000L
        const val RING_MS = 18_000L
    }
}

package studio.sim

import org.junit.Test
import studio.engine.director.Pace
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.kernel.PhoneId
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The hour on three phones, `titles/_fixtures/three`. */
@Suppress("MagicNumber") // The orders are short lists of pieces.
internal class PhoneOrdersTest {
    private val data = LocalSimulation.three

    @Test
    fun everyPermittedOrderEndsInTheSameFacts() {
        for (episode in FIRST..data.episodes.size) {
            val ends =
                List(SEEDS) { seed ->
                    val orders = orders(episode, seed)
                    val facts = orders.permitted.map(orders::facts).toList()
                    assertEquals(ORDERS, facts.size, "Episode $episode")
                    assertEquals(ONE, facts.toSet().size, "Episode $episode, replies $seed: $facts")
                    assertTrue(orders.agree(), "Episode $episode, replies $seed")
                    facts.first()
                }.toSet()
            assertTrue(ends.size > ONE, "The replies of episode $episode change nothing")
            System.out.appendLine("Episode $episode: $ORDERS orders of the phones, ${ends.size} ends")
        }
    }

    @Test
    fun aPieceStaysBehindWhatItNeeds() {
        // A road of the first piece lies on the phone of the last one.
        assertEquals(
            listOf(listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2)),
            orders(FIRST, ZERO).permitted.toList(),
        )
        // The second piece has a road for what was said in the first one.
        val night = data.episodes.size
        assertEquals(
            listOf(listOf(0, 1, 2), listOf(0, 2, 1), listOf(2, 0, 1)),
            orders(night, ZERO).permitted.toList(),
        )
        val torn = List(SEEDS) { orders(night, it) }.count { it.facts(listOf(1, 0, 2)) != it.facts(listOf(0, 1, 2)) }
        assertTrue(torn > ZERO, "The order that is not permitted changes nothing either")
        val both = sequenceOf(listOf(0, 1, 2), listOf(1, 0, 2))
        assertTrue(List(SEEDS) { orders(night, it) }.any { !it.agree(both) }, "Nobody would hear of it")
    }

    /** Also the first phone, when its piece comes later. */
    @Test
    fun inEveryOrderAConversationOpensOnThePhoneInTheHand() {
        val phones = assertNotNull(PhonesTable.TABLE.of(data.title))
        for (episode in FIRST..data.episodes.size) {
            val all = orders(episode, ZERO)
            for (order in all.permitted) {
                val chats = opened(all.arranged(order))
                assertEquals(chats.map { it.first }, chats.map { phones.deviceOf(it.second)?.id }, "$episode, $order")
            }
        }
    }

    /** Each conversation as it is opened, with the phone that is in the hand at that line. */
    private fun opened(pack: EpisodePack): List<Pair<PhoneId?, ThreadId>> {
        var hand = PhoneTurns.TABLE.of(pack)?.phone
        return pack.ops.mapNotNull { op ->
            val event = (op as? Op.Sys)?.event?.takeIf { it.kind == StoryEvents.HANDOVER }
            event?.let { hand = PhoneId(it.fields.getValue("phone")) }
            ((op as? Op.Enter)?.context as? OpContext.InThread)?.let { hand to it.id }
        }
    }

    @Test
    fun aThousandSeasonsEndAndNoRightReplyIsRefused() {
        val report = Fixtures.repoRoot().resolve("sim/build/three-smoke")
        val result = SimStudio(Fixtures.repoRoot()).run(SimRequest("three", SEASONS, SEED, null), report)
        assertTrue(result.successful, result.lines().joinToString())
        assertEquals(SEASONS, result.runs)
        val asked = Insisting()
        repeat(SEASONS) { run -> season(run.toLong(), asked) }
        assertTrue(asked.right > SEASONS)
        assertEquals(ZERO, asked.refused, "of ${asked.right} right replies")
    }

    @Test
    fun theSameSeedGivesTheSameHashAfterEveryStep() {
        repeat(SEEDS) { seed ->
            assertEquals(season(seed.toLong(), Random()), season(seed.toLong(), Random()))
        }
        assertNotEquals(season(SEED, Random()), season(SEED.inc(), Random()))
    }

    @Test
    fun theDirectorTakesTheRobotOverEveryPhone() {
        repeat(SEEDS) { seed -> runLiveSession(data, seed.toLong(), Pace.INSTANT) }
        assertEquals(runLiveSession(data, SEED, Pace.NORMAL), runLiveSession(data, SEED, Pace.NORMAL))
    }

    private fun orders(
        episode: Int,
        seed: Int,
    ): PhoneOrders {
        val start = checkNotNull(data.start(episode))
        return PhoneOrders(data.title, data.episodes[episode.dec()], start, Rng(seed.toLong()))
    }

    /** The hash of the world after every step of both episodes. */
    private fun season(
        seed: Long,
        policy: Policy<Input>,
    ): List<String> =
        buildList {
            for (episode in FIRST..data.episodes.size) {
                val start = checkNotNull(data.start(episode))
                val run = VmRun(data.episodes[episode.dec()], data.title.manifest.vocab) { add(WorldHash.of(it.world)) }
                assertEquals(Stop.ENDED, run.play(start, policy, Rng(seed).fork("$episode")).stop, "$seed $episode")
            }
        }

    /** A right reply that was taken closes its question, so a question that still stands refused it. */
    private class Insisting : Policy<Input> {
        var right = ZERO
        var refused = ZERO
        private var last: Move<Input>? = null
        private val random = Random<Input>()

        override fun choose(
            moves: List<Move<Input>>,
            history: List<Input>,
            rng: Rng,
        ): Move<Input> {
            val before = last?.takeIf { it.right == true }?.key
            if (before != null && history.isNotEmpty() && moves.any { it.key?.interaction == before.interaction }) {
                refused++
            }
            return random.choose(moves, history, rng).also {
                last = it
                if (it.right == true) right++
            }
        }
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val FIRST = 1
        const val ORDERS = 3
        const val SEEDS = 20
        const val SEED = 1L
        const val SEASONS = 1_000
    }
}

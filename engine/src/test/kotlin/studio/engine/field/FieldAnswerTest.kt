package studio.engine.field

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.EngineFixture
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.session.Intent
import studio.engine.session.ReplayCodes
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.given
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.fieldOption
import studio.script.model.story.fieldScene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FieldAnswerTest {
    private val raid = fieldFixture(FieldSamples.raid, FieldSamples.raidOrders)
    private val every =
        listOf(
            raid to FieldSamples.raidOrders,
            fieldFixture(FieldSamples.walk, FieldSamples.walkOrders) to FieldSamples.walkOrders,
            fieldFixture(FieldSamples.watch, FieldSamples.watchOrders) to FieldSamples.watchOrders,
        )

    private fun EngineFixture.waiting(): World = Vm.run(second, World.start(first, second)).world

    private fun EngineFixture.answer(input: Input): Step? = Vm.apply(second, waiting(), input).getOrNull()

    private fun submit(order: Order) = Input.Submit(QUESTION, order.target())

    private fun Step?.option(): Int? =
        this
            ?.world
            ?.pending
            ?.attempt(QUESTION)
            ?.tried
            ?.singleOrNull()

    /** Every way to send three units to three doors or to nobody. Three at the gate stop him, fewer pay for it. */
    @Test
    fun `every plan lands on the option of its end`() {
        val posts = listOf(null, "gate", "yard", "roof")
        val plans =
            weights.keys.fold(listOf(emptyList<Order.Move>())) { some, unit ->
                some.flatMap { plan -> posts.map { door -> plan + listOfNotNull(door?.let { Order.Move(it, unit) }) } }
            }
        assertEquals(PLANS, plans.distinct().size)
        for (plan in plans) {
            val strength = plan.filter { it.at == "gate" }.sumOf { weights.getValue(it.what) }
            val expected =
                if (strength == NOBODY) {
                    LOST
                } else if (strength >= ENOUGH) {
                    CLEAN
                } else {
                    COSTLY
                }
            assertEquals(expected, raid.answer(submit(Order(plan))).option(), "$plan")
        }
    }

    @Test
    fun `the order that stands on an option finds that option`() {
        for ((fixture, orders) in every) {
            for ((index, order) in orders.withIndex()) {
                assertEquals(index, fixture.answer(submit(order)).option(), "$order")
                assertEquals(index, fixture.answer(Input.Submit(QUESTION, Target.Pick(index))).option())
                assertEquals(index, fixture.answer(Input.Choose(QUESTION, index)).option())
            }
        }
    }

    @Test
    fun `of two options with the same end the first one takes the order`() {
        val twice = fieldFixture(FieldSamples.raid, FieldSamples.raidOrders + orderOf("gate" to "one"))
        assertEquals(COSTLY, twice.answer(submit(orderOf("gate" to "two"))).option())
    }

    @Test
    fun `an option takes the end of each of its orders and not only of the first`() {
        val (lost, clean, costly) = FieldSamples.raidOrders
        val two = raid.answering(listOf(costly, clean), listOf(lost))
        val names = listOf("held", "away")
        val taken = listOf(clean, costly, lost).map { names[assertNotNull(two.answer(submit(it)).option())] }
        assertEquals(listOf("held", "held", "away"), taken)
    }

    @Test
    fun `a broken order changes neither the world nor the journal`() {
        val twice = orderOf("gate" to "one", "yard" to "one")
        val broken =
            listOf(
                listOf(orderOf("cellar" to "one"), orderOf("gate" to "nine"), twice),
                listOf(orderOf(), orderOf("shop" to "left.near"), orderOf("bridge" to "right.far")),
                listOf(orderOf("gate-view" to "soon"), Order(List(ENOUGH) { Order.Move("gate-view", "$it") })),
            ).map { orders -> orders.map { it.target() } + Target.Text("one") + Target.Message(chat, "Ready.") }
        for ((index, targets) in broken.withIndex()) {
            val fixture = every[index].first
            fixture.sessionClock().use { time ->
                time.perform(Intent.SetPace(Pace.INSTANT))
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(OpContext.InThread(chat)))
                val before = time.director.world
                for (target in targets) {
                    time.director.intent(Intent.Play(Input.Submit(QUESTION, target)))
                    time.advanceUntilIdle()
                    val rejection = time.director.state.value.lastRejection
                    assertEquals(ProblemCode.ENGINE_INPUT_INVALID, rejection?.code, "$target")
                    assertEquals(before, time.director.world)
                    assertEquals(
                        emptyList(),
                        time.director.journal.inputs
                            .toList(),
                    )
                }
                time.perform(Intent.Play(submit(every[index].second.first())))
                assertEquals(ONCE, time.director.journal.inputs.size)
            }
        }
    }

    @Test
    fun `the order itself is kept and every replay reaches the same world`() {
        for ((fixture, orders) in every) {
            for ((index, order) in orders.withIndex()) {
                val before = fixture.waiting()
                val step = assertNotNull(fixture.answer(submit(order)))
                val journal = Journal().append(submit(order), before, step)
                assertEquals(listOf<Input>(submit(order).copy(option = index)), journal.inputs.toList())
                val codes = ReplayCodes(fixture.first, fixture.second, assertNotNull(step.world.result))
                val compact = codes.record(CurrentEpisode(before.episode, "", "", journal = journal))
                val result = step.world.result.copy(replay = compact)
                assertEquals(journal, ReplayCodes(fixture.first, fixture.second, result).journalOrNull())
                val again = assertNotNull(Vm.applyRecorded(fixture.second, before, journal.inputs.single()).getOrNull())
                assertEquals(WorldHash.of(step.world), WorldHash.of(again.world))
                assertEquals(order.target(), again.world.given(fixture.second, QUESTION))
            }
        }
    }

    @Test
    fun `an order that was taken once keeps its option when the scene has changed`() {
        val order = FieldSamples.raidOrders[CLEAN]
        val before = raid.waiting()
        val taken = Journal().append(submit(order), before, assertNotNull(raid.answer(submit(order)))).inputs.single()
        val (lost, clean, costly) = FieldSamples.raidOrders
        val moved = fieldFixture(FieldSamples.raid, listOf(clean, lost, costly))
        assertEquals(LOST, moved.answer(submit(order)).option(), "played anew it would end elsewhere")
        val walk = fieldFixture(FieldSamples.walk, FieldSamples.walkOrders)
        assertNull(walk.answer(submit(order)), "played anew it would be no order at all")
        for (after in listOf(moved, walk)) {
            val again = assertNotNull(Vm.applyRecorded(after.second, after.waiting(), taken).getOrNull())
            assertEquals(CLEAN, again.option())
            assertEquals(order.target(), again.world.given(after.second, QUESTION))
        }
    }

    @Test
    fun `letting the time pass is the silence of the question or an empty order`() {
        val fuse = "deadline" to JsonPrimitive(ONCE)

        fun after(
            sample: Int,
            vararg fields: Pair<String, JsonElement>,
        ): Int? {
            val scene = assertNotNull(every[sample].first.second.fieldScene(QUESTION))
            val step = fieldFixture(scene, every[sample].second, *fields).answer(Input.Timeout(QUESTION))
            assertNull(assertNotNull(step).world.pending.interaction, "the question is closed")
            return step.option()
        }
        assertEquals(LOST, after(RAID, fuse))
        assertEquals(CLEAN, after(RAID, *FieldSamples.silence(CLEAN)))
        assertEquals(EMPTY_ROLL, after(WATCH, fuse), "an empty roll")
        assertNull(after(WALK, fuse), "a walk has no empty order")
        assertEquals(LOST_WALK, after(WALK, *FieldSamples.silence(LOST_WALK)))
    }

    @Test
    fun `a mended scene keeps the saved game and a question without one is untouched`() {
        val truth = FieldSamples.raid.truth as FieldTruth.Raid
        val later = truth.copy(runners = truth.runners.map { it.copy(minute = it.minute.inc()) })
        val changed = fieldFixture(FieldSamples.raid.copy(truth = later), FieldSamples.raidOrders)
        assertEquals(raid.second.header.structureHash, changed.second.header.structureHash)
        assertNotEquals(raid.second.header.contentHash, changed.second.header.contentHash)
        val plain = raid.sceneless().second
        assertNull(plain.fieldScene(QUESTION))
        assertNull(plain.fieldOption(QUESTION, orderOf().target()))
        assertEquals(
            FieldBrief.Raid::class,
            raid.second
                .fieldScene(QUESTION)
                ?.brief
                ?.let { it::class },
        )
    }

    private companion object {
        const val QUESTION = FieldSamples.QUESTION
        const val LOST = 0
        const val CLEAN = 1
        const val COSTLY = 2
        const val LOST_WALK = 2
        const val RAID = 0
        const val WALK = 1
        const val WATCH = 2
        const val NOBODY = 0
        const val ENOUGH = 3
        const val PLANS = 64
        const val ONCE = 1
        const val EMPTY_ROLL = 1
        const val STRONG = 2
        val weights = mapOf("one" to ONCE, "two" to STRONG, "three" to ONCE)
        val chat =
            sample()
                .first.cast.threads
                .first()
                .id
    }
}

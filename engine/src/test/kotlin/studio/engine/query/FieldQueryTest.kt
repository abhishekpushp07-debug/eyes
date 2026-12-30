package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.EngineFixture
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.field.FieldSamples
import studio.engine.field.fieldFixture
import studio.engine.field.giving
import studio.engine.field.orderOf
import studio.engine.field.sceneless
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.play
import java.lang.reflect.Modifier
import java.util.IdentityHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FieldQueryTest {
    private val raid = fieldFixture(FieldSamples.raid, FieldSamples.raidOrders)
    private val walk = fieldFixture(FieldSamples.walk, FieldSamples.walkOrders)
    private val watch = fieldFixture(FieldSamples.watch, FieldSamples.watchOrders)

    private fun <T> EngineFixture.playing(use: SessionClock.() -> T): T =
        sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            val thread = first.cast.threads.first()
            time.perform(Intent.Focus(OpContext.InThread(thread.id)))
            time.use()
        }

    private val SessionClock.frame: SessionState get() = director.state.value

    private fun EngineFixture.frame(): SessionState = playing { frame }

    /** Everything that hangs on [root], through private fields too. */
    private fun reach(root: Any): Set<Any> {
        val seen = IdentityHashMap<Any, Unit>()
        val open = ArrayDeque(listOf(root))
        while (open.isNotEmpty()) {
            val one = open.removeFirst()
            if (seen.put(one, Unit) != null) continue
            when (one) {
                is Map<*, *> -> open.addAll((one.keys + one.values).filterNotNull())
                is Iterable<*> -> open.addAll(one.filterNotNull())
                else -> if (one.javaClass.name.startsWith("studio.")) open.addAll(one.fields())
            }
        }
        return seen.keys.toSet()
    }

    private fun Any.fields(): List<Any> =
        generateSequence<Class<*>>(javaClass) { it.superclass }
            .takeWhile { it.name.startsWith("studio.") }
            .flatMap { it.declaredFields.toList() }
            .filterNot { Modifier.isStatic(it.modifiers) || it.type.isPrimitive }
            .mapNotNull { field -> field.also { it.isAccessible = true }.get(this) }
            .toList()

    private fun Set<Any>.words() = filterIsInstance<String>()

    @Test
    fun `nothing of the truth hangs on a view before the order`() {
        val secrets =
            mapOf(
                raid to listOf("the man inside", "At the gate.", "Stop there!", "The gate stands open."),
                walk to listOf("the seller", "the porter", "He lights a lamp.", "bridge", "well"),
                watch to listOf("Got it."),
            )
        for ((fixture, words) in secrets) {
            val frame = fixture.frame()
            val scene = assertNotNull(frame.view.pack).let(FieldTable.TABLE::of)
            val whole = reach(assertNotNull(scene))
            assertEquals(words.toSet(), words.intersect(whole.words().toSet()), "the search finds them in the scene")
            assertTrue(whole.any { it is FieldTruth })

            val known = reach(assertNotNull(Field.view(frame)))
            assertEquals(emptySet(), words.intersect(known.words().toSet()))
            assertEquals(emptyList(), known.filter { it is FieldTruth || it is FieldScene || it is Degree })
            assertTrue(known.any { it is FieldBrief })
        }
    }

    @Test
    fun `a walk shows its corners one after the other and never goes back`() {
        val frame = walk.frame()
        val steps = FieldSamples.walkOrders[SEEN].moves
        val views =
            steps.runningFold(assertNotNull(Field.view(frame))) { at, move ->
                assertNotNull(Field.walk(frame, at, move))
            }
        val shown = views.map { view -> (view.brief as FieldBrief.Follow).corners.map { it.at } }
        val all = listOf("shop", "bridge", "well")
        assertEquals(listOf(listOf("shop"), listOf("shop", "bridge"), all, all), shown)
        val told = views.map { view -> view.run.moments.map { it.step.name } }
        val first = listOf("seen.shop")
        val second = first + listOf("noticed.the seller", "looked.bridge")
        assertEquals(listOf(emptyList(), first, second, second + "seen.well"), told)
        assertEquals(listOf(false, false, false, true), views.map { it.run.over })
        val called =
            views
                .last()
                .run.moments
                .flatMap { it.calls }
        assertEquals(listOf("Somebody waved at him."), called.map { it.line })

        val (start, corner) = views
        assertNull(Field.walk(frame, corner, steps.first()), "the shop lies behind him")
        assertNull(Field.walk(frame, corner, Order.Move("bridge", "back.far")))
        assertNull(Field.walk(frame, start, steps.last()), "nobody jumps over a corner")
        assertNull(Field.walk(frame, views.last(), steps.last()))
        for (view in views) {
            assertEquals(view, Field.view(frame, view.order), "a closed app comes back to the same corner")
        }
        assertNull(Field.view(frame, orderOf("bridge" to "right.far")))
    }

    @Test
    fun `whoever loses him sees no further corner`() {
        val frame = walk.frame()
        val lost = assertNotNull(Field.view(frame, FieldSamples.walkOrders[GONE]))
        assertTrue(lost.run.over)
        assertEquals(listOf("shop"), (lost.brief as FieldBrief.Follow).corners.map { it.at })
        assertNull(Field.walk(frame, lost, Order.Move("bridge", "right.far")))
    }

    @Test
    fun `the run is the engine's own and comes minute by minute`() {
        val every =
            listOf(
                Triple(raid, FieldSamples.raid, FieldSamples.raidOrders),
                Triple(walk, FieldSamples.walk, FieldSamples.walkOrders),
                Triple(watch, FieldSamples.watch, FieldSamples.watchOrders),
            )
        for ((fixture, scene, orders) in every) {
            val open = fixture.frame()
            for (order in orders) {
                val frame = open.giving(order)
                val steps = assertNotNull(scene.play(order)).steps
                val whole = assertNotNull(Field.run(frame, order))
                assertEquals(steps, whole.moments.map { it.step })
                assertTrue(whole.over)
                for (minute in BEFORE..LAST_MINUTE) {
                    val part = assertNotNull(Field.run(frame, order, minute))
                    assertEquals(whole.moments.filter { it.step.minute <= minute }, part.moments.toList())
                    assertEquals(steps.none { it.minute > minute }, part.over, "$order, minute $minute")
                }
            }
            val nowhere = orderOf("cellar" to "one")
            assertNull(Field.run(open.giving(nowhere), nowhere))
            assertNull(Field.view(open, nowhere))
        }
    }

    @Test
    fun `the unit that stands there says it and every call is said once`() {
        fun EngineFixture.said(order: Order) =
            assertNotNull(Field.run(frame().giving(order), order)).moments.flatMap { moment ->
                moment.calls.map { "${moment.step.minute} ${it.sign}: ${it.line}" }
            }
        val both = orderOf("gate" to "one", "gate" to "two")
        assertEquals(listOf("1 Unit 1: At the gate.", "2 Unit 1: Stop there!"), raid.said(both))
        assertEquals(listOf("1 Unit 3: At the gate.", "2 Unit 3: Stop there!"), raid.said(orderOf("gate" to "three")))
        assertEquals(listOf("2 Desk: The gate stands open."), raid.said(orderOf("yard" to "one")))

        val signed = FieldSamples.raid.copy(calls = FieldSamples.raid.calls.map { it.copy(sign = "Desk") })
        assertEquals(raid.said(both), fieldFixture(signed, FieldSamples.raidOrders).said(both), "the unit goes first")

        val truth = FieldSamples.raid.truth as FieldTruth.Raid
        val early =
            FieldSamples.raid.copy(
                truth = truth.copy(runners = truth.runners.map { it.copy(minute = AT_ONCE) }),
            )
        val late = fieldFixture(early, listOf(orderOf()))
        val expected = listOf("0 Desk: The gate stands open.", "1 Unit 1: At the gate.", "1 Unit 1: He is out.")
        assertEquals(expected, late.said(both), "two units come late, and one of them says so")
    }

    @Test
    fun `there is no scene behind a lock, after the answer or at another question`() {
        raid.sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            assertNull(Field.view(time.frame), "the phone is locked")
        }
        raid.playing {
            val before = assertNotNull(Field.view(frame))
            assertEquals(Field.View(FieldSamples.raid.brief, Order(emptyList()), Field.Run(NOBODY, false)), before)
            val plan = FieldSamples.raidOrders.last()
            assertEquals(plan, Field.view(frame, plan)?.order, "a plan that is kept comes back")
            perform(Intent.Play(Input.Submit(FieldSamples.QUESTION, plan.target())))
            assertNull(Field.view(frame))
            assertNull(Field.run(frame, plan))
        }
        assertNull(Field.view(raid.sceneless().frame()))
    }

    private companion object {
        const val SEEN = 1
        const val GONE = 2
        const val BEFORE = -1
        const val AT_ONCE = 0
        const val LAST_MINUTE = 45
        val NOBODY = emptyList<Field.Moment>().toPersistentList()
    }
}

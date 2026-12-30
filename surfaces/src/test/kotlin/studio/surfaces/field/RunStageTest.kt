package studio.surfaces.field

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Field
import studio.engine.vm.WorldHash
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.scene.PlanPoint
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolStorage
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What an order sets off, on a real session: seen in full, the same after a new start, and answered once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes and centimetres.
internal class RunStageTest {
    private val words = Words.of("en")
    private val orders = listOf(HouseSample.late, HouseSample.clean, HouseSample.costly)

    /** Nobody speaks, so each minute lasts as long as the clock says. */
    private val evening = fieldEvening(HouseSample.scene.copy(calls = emptyList()), *orders.toTypedArray())

    /** What the story got, where it stands now, and what was seen on the way. */
    private data class Told(
        val sent: List<Target>,
        val inputs: Int,
        val world: String,
        val seen: List<String>,
    )

    @Test
    fun whoeverClosesTheAppComesBackToHisOrderAndSeesItAgain() {
        for (order in orders) {
            val straight = told { it.send(this, order) }
            assertEquals(listOf<Target>(order.target()) to 1, straight.sent to straight.inputs)
            val storage = ToolStorage()
            evening.play(storage) { phone ->
                phone.send(this, order)
                advance(MINUTE * 2)
                assertEquals(words.minutes(2), minute())
                assertTrue(phone.sent.isEmpty())
            }
            val again =
                told(storage) { phone ->
                    phone.settle(this)
                    assertEquals(order, Field.view(phone.run.state)?.order)
                    assertEquals(words.minutes(0), minute())
                    val buttons = nodes().filter { it.clickable && !it.choosesForm }.map { it.label }
                    assertEquals(listOf(words.text(P65Words.FASTER)), buttons)
                }
            assertEquals(straight, again)
        }
    }

    @Test
    fun fasterChangesNoStep() {
        val calm = told { it.send(this, HouseSample.late) }
        val quick =
            told(looks = FEW) {
                it.send(this, HouseSample.late)
                pick(words.text(P65Words.FASTER))
            }
        assertEquals(calm, quick)
        assertEquals((0..6).map(words::minutes), calm.minutes())
        assertTrue(calm.seen.any { it == "${words.minutes(3)}\nside door: Open, somebody got out" }, "${calm.seen}")
        assertTrue(calm.seen.last().endsWith("\nyard door: Six is too late"), "${calm.seen}")
    }

    /** What he sent them for stands on the screen for its three seconds, however much he was in a hurry. */
    @Test
    fun theLastMinuteLastsAsLongForWhoeverIsInAHurry() {
        val clock = RunClock()
        clock.hurry()
        spokenScreen({ LaunchedEffect(clock) { clock.run(last = 1) {} } }) {
            advance(MINUTE / 3)
            assertEquals(1 to false, clock.minute to clock.over)
            advance(MINUTE * 2 / 3)
            assertFalse(clock.over)
            advance(MINUTE / 2)
            assertTrue(clock.over)
        }
    }

    /** One man through two doors. Told twice alike, he would look like two who got away. */
    @Test
    fun whoeverGoesThroughASecondDoorIsNoSecondMan() {
        val run = HouseSample.run(HouseSample.late)
        val lines = mapOf(3 to "side door: Open, somebody got out", 4 to "yard door: Open, he got through here too")
        for ((minute, line) in lines) {
            spokenScreen({
                fieldDesk { runStage(HouseSample.sent(HouseSample.late, minute), run, HouseSample.plan) }
            }) {
                assertEquals(line, nodes().first { SemanticsProperties.LiveRegion in it.config }.label)
                assertTrue(nodes().any { it.label == words.text(P65Words.OPENED) }, "the plan shows the open door")
            }
        }
    }

    /** Held and yet it cost something: the line says why. */
    @Test
    fun aWoundHasItsReason() =
        spokenScreen({
            fieldDesk {
                val draft = HouseSample.sent(HouseSample.costly, minute = 3)
                runStage(draft, HouseSample.run(HouseSample.costly), HouseSample.plan)
            }
        }) {
            val said = nodes().first { SemanticsProperties.LiveRegion in it.config }.label
            assertTrue("side door: Stopped\nside door: Too few. Two is hurt" in said, said)
        }

    @Test
    fun theEndCannotBeHurried() {
        for ((minute, more) in listOf(5 to true, 6 to false)) {
            spokenScreen({
                fieldDesk {
                    runStage(
                        HouseSample.sent(HouseSample.late, minute),
                        HouseSample.run(HouseSample.late),
                        HouseSample.plan,
                    )
                }
            }) {
                val faster = nodes().single { it.label == words.text(P65Words.FASTER) }
                assertEquals(more, SemanticsProperties.Disabled !in faster.config)
            }
        }
    }

    @Test
    fun aLookIntoAChatStopsTheRunWhereItIs() =
        evening.play { phone ->
            phone.send(this, HouseSample.late)
            advance(MINUTE * 2)
            phone.open = false
            nodes()
            advance(MINUTE * 2)
            phone.open = true
            assertEquals(words.minutes(2), minute())
        }

    @Test
    fun withReducedMotionAMarkStandsAndChangesPlaceOnceAMinute() {
        for (still in listOf(true, false)) {
            val draft = HouseSample.sent(HouseSample.late)
            spokenScreen({
                LaunchedEffect(draft) { draft.clock.run(last = 6) {} }
                StudioTheme(dark = false, reduceMotion = still) {
                    fieldDesk { runStage(draft, HouseSample.run(HouseSample.late), HouseSample.plan) }
                }
            }) {
                val start = place("Six")
                advance(MINUTE / 2)
                if (still) assertEquals(start, place("Six")) else assertNotEquals(start, place("Six"))
                advance(MINUTE / 2)
                assertNotEquals(start, place("Six"))
            }
        }
    }

    @Test
    fun aMarkWalksItsWholeWayAndNoFurther() {
        val way = listOf(PlanPoint(0, 0), PlanPoint(100, 0), PlanPoint(100, 300))
        val spots = listOf(-1f, 0f, 0.25f, 0.5f, 1f, 2f).map(way::along)
        val (start, corner, end) = way
        assertEquals(listOf(start, start, corner, PlanPoint(100, 100), end, end), spots)
        assertEquals(PlanPoint(100, 200) to start, way.along(1f, before = 100) to listOf(start).along(0.5f, before = 9))
    }

    private fun told(
        storage: ToolStorage = ToolStorage(),
        looks: Int = MANY,
        begin: SpokenScreen.(FieldPhone) -> Unit,
    ): Told {
        var told: Told? = null
        evening.play(storage) { phone ->
            begin(phone)
            val seen = mutableListOf<String>()
            repeat(looks) {
                look()?.let(seen::add)
                advance(LOOK)
            }
            phone.settle(this)
            assertNull(phone.run.state.interaction)
            val world = WorldHash.of(phone.run.step.world)
            told = Told(phone.sent.toList(), phone.run.state.committedInputs, world, seen.distinct())
        }
        return checkNotNull(told)
    }

    private fun Told.minutes() = seen.map { it.lineSequence().first() }.distinct()

    private fun SpokenScreen.minute(): String = checkNotNull(look()).lineSequence().first()

    /** The minute, and under it what a screen reader says by itself. Null once the run has left the screen. */
    private fun SpokenScreen.look(): String? {
        val nodes = nodes()
        val minute = nodes.map { it.label }.singleOrNull { label -> (0..9).any { label == words.minutes(it) } }
        return minute?.let { "$it\n${nodes.first { SemanticsProperties.LiveRegion in it.config }.label}" }
    }

    private fun SpokenScreen.place(sign: String) = nodes().single { it.label == sign }.boundsInRoot

    private companion object {
        const val MINUTE = 3_000L
        const val LOOK = 250L

        /** Enough for the longest of these runs, and far too few for it if nobody hurries. */
        const val MANY = 80
        const val FEW = 32
    }
}

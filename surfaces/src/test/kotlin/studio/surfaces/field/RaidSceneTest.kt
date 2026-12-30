@file:Suppress("MagicNumber") // Points on the screen and corners of a way.

package studio.surfaces.field

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.OpeningKind
import studio.script.model.scene.PlanPoint
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RaidSceneTest {
    private val words = Words.of("en")
    private val brief = HouseSample.brief
    private val planned = Order(listOf(Order.Move("yard", "two"), Order.Move("gate", "four")))

    @Test
    fun aTapADragAndAButtonGiveTheSameOrder() {
        val tapped = RaidDraft(brief)
        play(tapped) {
            mark("Two").activate()
            door("yard").activate()
            mark("Four").activate()
            door("gate").activate()
            send()
        }
        val dragged = RaidDraft(brief)
        play(dragged) {
            drag("Two", "yard")
            drag("Four", "gate")
            send()
        }
        val pressed = RaidDraft(brief)
        play(pressed, plan = null) {
            for ((unit, door) in listOf("two" to "yard", "four" to "gate")) {
                card(HouseSample.unit(unit).sign).activate()
                nodes().single { it.clickable && it.label == offer(unit, door) }.activate()
            }
            send()
        }
        assertEquals(List(3) { planned }, listOf(tapped, dragged, pressed).map { it.given })
    }

    /** Two names at the front gate push the mark of a unit aside. It is dragged from where it lies and not from its start. */
    @Test
    fun aMarkThatWasPushedAsideStillReachesItsDoor() {
        val draft = RaidDraft(brief, mapOf("two" to "gate", "four" to "gate"))
        spokenScreen({ tightDesk { raidScene(draft, HouseSample.plan, "Who takes which door?") } }) {
            drag("Four", "side")
        }
        assertEquals(mapOf("two" to "gate", "four" to "side"), draft.posts.toMap())
    }

    /** Its way leaves the mark itself. Dashes that begin beside it would belong to nobody. */
    @Test
    fun theWayOfAPushedMarkBeginsWhereTheMarkLies() {
        val draft = RaidDraft(brief, mapOf("two" to "gate", "four" to "gate"))
        var ink = Color.Unspecified
        val scene =
            @Composable {
                ink = Studio.colors.accent
                raidScene(draft, HouseSample.plan, "Who takes which door?")
            }
        spokenScreen({ tightDesk(scene) }) {
            val marks = brief.units.map { mark(it.sign).boundsInRoot }
            assertTrue(marks.map { it.center.y }.distinct().size > 1, "nobody was pushed aside: $marks")
            val picture = drawn()
            val gate = nodes().single { it.label.startsWith("front gate") && !it.clickable }.boundsInRoot
            for ((unit, mark) in brief.units.zip(marks).filter { (unit) -> unit.id in draft.posts }) {
                val free =
                    (0..PARTS).map { lerp(mark.center, gate.center, it / PARTS.toFloat()) }.filter { spot ->
                        (marks + gate).none { spot in it.inflate(PEN) }
                    }
                val dashes = free.count { Color(picture.getPixel(it.x.toInt(), it.y.toInt())) == ink }
                assertTrue(dashes * THIRD > free.size, "${unit.sign}: $dashes of ${free.size} from $mark to $gate")
            }
        }
    }

    @Test
    fun aUnitThatWasSentCanBeKeptBack() {
        val draft = RaidDraft(brief, planned.moves.associate { it.what to it.at })
        play(draft, plan = null) {
            card("Two").activate()
            pick(words.text(P65Words.STAY))
            assertTrue(nodes().any { it.label == "Two stays here, Four at the front gate, Six stays here" })
        }
        assertEquals(mapOf("four" to "gate"), draft.posts.toMap())
    }

    /** The minute of arrival is what he plans with. A picture proves no number (decision 88). */
    @Test
    fun theDoorSaysWhoComesAndInHowManyMinutes() =
        play(RaidDraft(brief, planned.moves.associate { it.what to it.at })) {
            val said = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
            for ((unit, minutes) in listOf("Two" to 4, "Four" to 1)) {
                assertEquals(1, said.count { it == "$unit · ${words.minutes(minutes)}" }, "$said")
            }
        }

    @Test
    fun aDoorOutOfReachIsNotOfferedAndCatchesNothing() {
        val draft = RaidDraft(brief)
        play(draft) {
            mark("Four").activate()
            assertFalse(door("yard").clickable)
            assertTrue(door("gate").clickable && door("side").clickable)
            val offers = nodes().filter { it.clickable }.map { it.label }
            assertTrue(offer("four", "side") in offers)
            assertTrue(offers.none { it.startsWith("yard door") || it.endsWith(", yard door") }, "$offers")
            mark("Four").activate()
            drag("Four", "yard")
        }
        assertTrue(draft.posts.isEmpty())
        val plan = HouseSample.plan
        val map =
            PlanMap(
                plan.frame,
                Size(plan.frame.width.toFloat(), plan.frame.depth.toFloat()),
                PlanLook.whole(plan.frame),
            )
        val yard = map.of(checkNotNull(plan.door("yard")))
        assertEquals("gate", plan.caught(HouseSample.unit("four"), yard, map, Float.MAX_VALUE))
        assertEquals("yard", plan.caught(HouseSample.unit("two"), yard, map, Float.MAX_VALUE))
        draft.post(HouseSample.unit("four"), "yard")
        assertTrue(draft.posts.isEmpty())
    }

    @Test
    fun theSentenceNamesEveryUnitAndTheOneThatStays() {
        val draft = RaidDraft(brief, planned.moves.associate { it.what to it.at })
        val sentence = "Two at the yard door, Four at the front gate, Six stays here"
        assertEquals(sentence, draft.sentence(words))
        play(draft) { assertTrue(nodes().any { it.label == sentence }) }
        for (locale in listOf("hi", "hi-Latn")) {
            val said = draft.sentence(Words.of(locale))
            assertTrue(brief.units.all { it.sign in said }, said)
        }
    }

    @Test
    fun aPressAsksAndARestingFingerSendsOnce() {
        val draft = RaidDraft(brief, planned.moves.associate { it.what to it.at })
        play(draft) {
            val button = nodes().single { it.label == words.text(P65Words.ORDER) }.boundsInRoot.center
            touch(listOf(button))
            assertTrue(draft.asking && draft.given == null)
            pick(words.text(P65Words.NOT_YET))
            touch(listOf(nodes().single { it.label == words.text(P65Words.ORDER) }.boundsInRoot.center), restMs = LONG)
        }
        assertEquals(planned, draft.given)
        draft.post(HouseSample.unit("six"), "gate")
        draft.pick(HouseSample.unit("six"))
        draft.give()
        assertEquals(planned, draft.given)
        assertEquals(planned.moves.size, draft.posts.size)
        assertNull(draft.picked)
    }

    /** A plan that was not begun looks the same, so a resting finger is asked as well. */
    @Test
    fun anOrderThatSendsNobodyIsAskedAboutAndCounts() {
        val draft = RaidDraft(brief)
        play(draft) {
            touch(listOf(nodes().single { it.label == words.text(P65Words.ORDER) }.boundsInRoot.center), restMs = LONG)
            assertTrue(draft.asking && draft.given == null)
            assertTrue(nodes().any { it.label == "Two stays here, Four stays here, Six stays here" })
            pick(words.text(P65Words.NOBODY))
        }
        assertEquals(Order(emptyList()), draft.given)
    }

    @Test
    fun whoeverMovesAUnitAgainHasNotDecidedYet() {
        val draft = RaidDraft(brief, planned.moves.associate { it.what to it.at })
        draft.ask(open = true)
        draft.pick(HouseSample.unit("six"))
        assertFalse(draft.asking)
        draft.ask(open = true)
        assertNull(draft.picked)
        draft.post(HouseSample.unit("six"), "gate")
        assertFalse(draft.asking)
    }

    @Test
    fun theLastQuestionIsInReachWithLargeLetters() {
        val draft = RaidDraft(brief, planned.moves.associate { it.what to it.at })
        spokenScreen(
            { tightDesk { raidScene(draft, HouseSample.plan, "Somebody will run. Which door does each take?") } },
        ) {
            assertInReach(words.text(P65Words.ORDER))
            pick(words.text(P65Words.ORDER))
            for (word in listOf(P65Words.SEND, P65Words.NOT_YET)) assertInReach(words.text(word))
        }
    }

    @Test
    fun aWayGoesAroundTheHouseAndThroughNoWindow() {
        val plan = HouseSample.plan
        val from = plan.start(brief, HouseSample.unit("two"))
        val yard = checkNotNull(plan.door("yard"))
        val way = plan.route(from, "yard")
        assertEquals(from to yard, way.first() to way.last())
        assertTrue(way.size > 3, "$way")
        assertTrue(way.zipWithNext().dropLast(1).all { (a, b) -> plan.closed().none { it.cuts(a, b) } }, "$way")
        assertEquals(listOf(from, plan.door("gate")), plan.route(from, "gate"))
        assertEquals(emptyList(), plan.route(from, "roof"))
    }

    /** A door on the open card of a unit. */
    private fun offer(
        unit: String,
        door: String,
    ): String = "${words.minutes(HouseSample.unit(unit).walk.getValue(door))}, ${brief.doors.getValue(door)}"

    private fun play(
        draft: RaidDraft,
        plan: FloorPlan? = HouseSample.plan,
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen({ fieldDesk { raidScene(draft, plan, "Who takes which door?") } }, play)

    private fun SpokenScreen.send() {
        pick(words.text(P65Words.ORDER))
        pick(words.text(P65Words.SEND))
    }

    private fun SpokenScreen.drag(
        sign: String,
        door: String,
    ) {
        val from = mark(sign).boundsInRoot.center
        val to = door(door).boundsInRoot.center
        touch(listOf(from, from + Offset(0f, -SLOP), to + Offset(EDGE, EDGE)))
    }

    /** The unit on the plan. Its card says more than the call sign. */
    private fun SpokenScreen.mark(sign: String): SemanticsNode = nodes().single { it.clickable && it.label == sign }

    private fun SpokenScreen.card(sign: String): SemanticsNode =
        nodes().single { it.config.getOrNull(SemanticsProperties.Selected) != null && it.label.startsWith(sign) }

    private fun SpokenScreen.door(id: String): SemanticsNode {
        val name = brief.doors.getValue(id)
        val shown = nodes().filter { it.label.startsWith(name) }
        return shown.minBy { it.boundsInRoot.top }
    }

    private companion object {
        const val SLOP = 40f
        const val EDGE = 20f
        const val LONG = 900L
        const val PARTS = 200
        const val PEN = 3f
        const val THIRD = 3
    }
}

private fun FloorPlan.closed() =
    walls.flatMap { wall ->
        val length = wall.from.distanceTo(wall.to)
        val gaps = wall.openings.filter { it.kind == OpeningKind.GAP }
        check(gaps.isEmpty() && length > 0)
        listOf(wall.from to wall.to)
    }

/** Two lines cross when the ends of each lie on different sides of the other. */
private fun Pair<PlanPoint, PlanPoint>.cuts(
    a: PlanPoint,
    b: PlanPoint,
): Boolean = side(first, second, a) * side(first, second, b) < 0 && side(a, b, first) * side(a, b, second) < 0

private fun side(
    a: PlanPoint,
    b: PlanPoint,
    c: PlanPoint,
): Long = (b.x - a.x).toLong() * (c.y - a.y) - (b.y - a.y).toLong() * (c.x - a.x)

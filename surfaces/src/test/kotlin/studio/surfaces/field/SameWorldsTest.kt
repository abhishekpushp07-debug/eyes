package studio.surfaces.field

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorSnapshot
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.session.ViewState
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall
import studio.script.model.story.play
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolStorage
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Three scenes, three ends of each, three forms: a finger on the glass, no clock, and words alone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a watch.
internal class SameWorldsTest {
    private val said = RadioCall("kept.gate", "Desk", "That one is on the roll.")
    private val van = FieldTruth.Window(600, 1_199, Degree.COSTLY)
    private val door = FieldTruth.Window(1_200, 1_799, Degree.CLEAN)
    private val watch = FieldScene(GateSample.watch, FieldTruth.Watch(listOf(van, door)), listOf(said))
    private val lost = RadioCall("lost.stall", "Desk", "I cannot see him. Can you?")

    /** Best end first. */
    private val scenes =
        listOf(
            watch to listOf(kept(0, 1_200), kept(600), kept(1_800)),
            StreetSample.scene.copy(calls = listOf(lost)) to
                listOf(
                    walk("lamps.near", "steps.far", "shed.far"),
                    walk("lamps.near", "steps.near", "shed.near"),
                    StreetSample.lost,
                ),
            HouseSample.scene to listOf(HouseSample.clean, HouseSample.costly, HouseSample.late),
        )

    @Test
    fun nineEndsInThreeFormsLeaveTheSameFileAndTheSameWorld() {
        for ((scene, orders) in scenes) {
            assertEquals(Degree.entries, orders.map { scene.play(it)?.degree })
            val worlds =
                orders.map { order ->
                    val (seen, slow, words) = FieldForm.entries.map { told(scene, orders, order, it) }
                    for ((form, told) in listOf("slow" to slow, "words" to words)) {
                        assertContentEquals(seen.file, told.file, "$form $order")
                        assertEquals(seen.world, told.world, "$form $order")
                        assertEquals(emptySet(), told.read - seen.read - GO_ON, "$form $order says more than the scene")
                        assertTrue(told.read.containsAll(seen.calls), "$form $order: ${seen.calls} in ${told.read}")
                    }
                    seen.world
                }
            assertEquals(orders.size, worlds.toSet().size)
        }
    }

    /** The [file] of the story, its [world], all he has [read] on the way, and the [calls] among it. */
    private class Told(
        val file: ByteArray,
        val world: String,
        val read: Set<String>,
        val calls: Set<String>,
    )

    private fun told(
        scene: FieldScene,
        orders: List<Order>,
        order: Order,
        form: FieldForm,
    ): Told {
        val storage = ToolStorage()
        val read = mutableSetOf<String>()
        var world: String? = null
        val time = if (form.clock) TimePolicy.Standard else TimePolicy.Untimed
        fieldEvening(scene, *orders.toTypedArray()).play(storage, time) { phone ->
            val road = Road(this, phone, form, read)
            if (form == FieldForm.WORDS) road.press(EN.text(P65Words.TEXT))
            when (val brief = scene.brief) {
                is FieldBrief.Watch -> road.watch(order)
                is FieldBrief.Follow -> road.follow(brief, order)
                is FieldBrief.Raid -> road.raid(order)
            }
            road.toTheEnd()
            assertEquals(listOf<Target>(order.target()), phone.sent)
            assertEquals(1, phone.run.state.committedInputs)
            world = phone.run.session.debugHash()
        }
        val calls = scene.calls.map { call -> call.line }.flatMap { line -> read.filter { it.endsWith(line) } }
        return Told(storage.story(), checkNotNull(world), read, calls.toSet())
    }

    /** What is saved, without what only the phone and its clock know. */
    private fun ToolStorage.story(): ByteArray {
        val file = checkNotNull(AtomicStore(this).load().getOrNull())
        val current = file.current?.copy(playSeconds = 0, director = DirectorSnapshot())
        return SaveCodec.encode(
            file.copy(view = ViewState(), createdMs = 0, updatedMs = 0, playSeconds = 0, current = current),
        )
    }

    /** One player in one form. Everything that stands on the screen on his way is [read]. */
    private class Road(
        private val screen: SpokenScreen,
        private val phone: FieldPhone,
        private val form: FieldForm,
        private val read: MutableSet<String>,
    ) {
        fun watch(order: Order) {
            for (move in order.moves) {
                val line = GateSample.watch.sights.single { it.frame == move.what.toInt() }.line
                until({ now(line) }) { if (form.clock) screen.advance(LOOK) else press(EN.text(P65Words.WATCH)) }
                press(EN.text(P65Words.KEEP))
            }
            press(EN.text(P65Words.DOWN))
            press(EN.text(P65Words.YES))
        }

        /** The picture that stands there, or the newest line of the list. */
        private fun now(line: String): Boolean {
            val sights = GateSample.watch.sights.map { it.line }
            return look().flatMap { it.words }.first { it in sights } == line
        }

        fun follow(
            brief: FieldBrief.Follow,
            order: Order,
        ) {
            for ((corner, move) in brief.corners.zip(order.moves)) {
                press(corner.ways.getValue(move.what.substringBefore('.')))
                press(EN.text(if (move.what.endsWith(FieldBrief.NEAR)) P65Words.NEAR else P65Words.FAR))
                press(EN.text(P65Words.GO))
            }
            press(EN.text(P65Words.ON))
        }

        fun raid(order: Order) {
            for (move in order.moves) {
                press(HouseSample.unit(move.what).sign)
                press(HouseSample.brief.doors.getValue(move.at))
            }
            press(EN.text(P65Words.ORDER))
            press(EN.text(P65Words.SEND))
        }

        /** Where a clock runs he only watches. Without one every step is his. */
        fun toTheEnd() {
            phone.settle(screen)
            until({ phone.sent.isNotEmpty() }) {
                if (form.clock) screen.advance(LOOK) else press(EN.text(P65Words.ON))
                look()
                phone.settle(screen)
            }
        }

        fun press(word: String) {
            val button = look().firstOrNull { node -> node.clickable && node.words.any { it == word } }
            checkNotNull(button) { "$word is not on the screen: ${screen.nodes().flatMap { it.words }}" }
            if (form.clock) screen.touch(listOf(button.boundsInRoot.center)) else button.activate()
            look()
        }

        private fun look(): List<SemanticsNode> {
            val nodes = screen.nodes()
            if (phone.sent.isEmpty()) assertEquals(2, nodes.count { it.choosesForm }, "The two switches never hide")
            nodes.flatMapTo(read) { it.words }
            return nodes
        }

        private fun until(
            done: () -> Boolean,
            step: () -> Unit,
        ) {
            var left = PATIENCE
            while (!done()) {
                check(left-- > 0) { "It never came: $read" }
                step()
            }
        }
    }

    private companion object {
        val EN = Words.of("en")

        /** The one button that only a form without a clock needs. */
        val GO_ON = EN.text(P65Words.ON)

        /** Short enough to see every second of the story. */
        const val LOOK = 400L
        const val PATIENCE = 400

        /** What this thing says, one by one, however it is put together. */
        val SemanticsNode.words: List<String>
            get() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + description

        fun kept(vararg frames: Int) =
            Order(frames.map { Order.Move(GateSample.watch.clip.value, it.toString()) })

        fun walk(vararg steps: String) =
            Order(listOf("stall", "bridge", "well").zip(steps) { at, step -> Order.Move(at, step) })
    }
}

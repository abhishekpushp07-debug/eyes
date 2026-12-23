package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.Ambient
import studio.engine.director.Cue
import studio.engine.director.CueBus
import studio.engine.director.RevealLoop
import studio.engine.director.Tension
import studio.engine.director.signals
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CuesTest {
    private val fixture = sample()
    private val title = fixture.first
    private val context =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val sender =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val line = Item.Bubble(FIRST, null, sender, Body.Text("Ready"))

    @Test
    fun boundCueReplacesTheDefaultAndCarriesTheStageChanges() {
        val fields =
            JsonObject(
                mapOf(
                    "cue" to JsonPrimitive("bright"),
                    "tension" to JsonPrimitive(LEVEL),
                    "ambient" to JsonPrimitive("rain"),
                ),
            )
        val bound = title.signals(context, line, context, fields, changedContext = true)
        assertEquals(Cue("bright", context), bound.cue)
        assertEquals(Tension(LEVEL), bound.tension)
        assertEquals(Ambient("rain"), bound.ambient)
        val ordinary = title.signals(context, line, context, null, changedContext = false)
        assertEquals(Cue("message.incoming", context), ordinary.cue)
    }

    @Test
    fun aBurstIsImmediateAndAPausedOrMissedCueNeverReplays() {
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, fixture.second, clock) }, { it.state }).use { time ->
            val bus = CueBus()
            val emitted = mutableListOf<Pair<Long, Cue>>()
            val cue = Cue("test", context)
            bus.publish(cue, paused = false)
            time.observe(bus.events) { emitted.add(time.nowMs to it) }
            repeat(COUNT) { index ->
                time.after(INTERVAL * index) { bus.publish(cue, paused = false) }
            }
            time.advanceUntilIdle()
            bus.publish(cue, paused = true)
            time.advance(INTERVAL)
            val late = mutableListOf<Cue>()
            time.observe(bus.events) { late.add(it) }
            time.advanceUntilIdle()
            assertEquals(List(COUNT) { INTERVAL * it to cue }, emitted)
            assertTrue(late.isEmpty())
        }
    }

    @Test
    fun aFiveBubbleBurstMakesOneCueAtEachRevealInstant() {
        val pack = fixture.second
        val world = World.start(title, pack)
        val emits = List(COUNT) { index -> Emit.ItemAdded(context, line.copy(seq = index.inc())) }
        val step = Step(world.copy(seq = COUNT), emits.toPersistentList(), Block.NeedsChoice(FIRST))
        val live = VirtualDirector({ s, c -> RevealLoop(s, title, pack, c, locked = false) }, { it.state })
        live.use { time ->
            val heard = mutableListOf<Long>()
            time.observe(time.director.cues) { heard.add(time.nowMs) }
            time.director.focus(context)
            time.director.onStep(step)
            time.advanceUntilIdle()
            val reveals =
                time.timeline().zipWithNext().mapNotNull { (prior, current) ->
                    current.atMs.takeIf { current.state.revealed > prior.state.revealed }
                }
            assertEquals(COUNT, reveals.size)
            assertEquals(reveals, heard)
        }
    }

    private companion object {
        const val FIRST = 1
        const val LEVEL = 0.6
        const val COUNT = 5
        const val INTERVAL = 30L
    }
}

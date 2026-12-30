package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.engine.social.day
import studio.engine.social.me
import studio.engine.social.pack
import studio.engine.social.pond
import studio.engine.social.say
import studio.engine.social.villageTitle
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The story offered him a line as evidence and he kept the line itself. In the next episode it is evidence all the same. */
@Suppress("MagicNumber")
internal class KeptForTomorrowTest {
    private val pin = PinId("P01")
    private val clock = PinId("P02")
    private val offered = PlayerPin(pond, 1, 1)
    private val evening =
        pack(
            1,
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("Walking home", day(1, 23, 10)),
                say("Good night", day(1, 23, 20)),
                Op.Grant(pin, GrantMode.MANUAL),
                say("Sleep well", day(1, 23, 30), me.id),
                Op.Grant(clock, GrantMode.MANUAL),
                Op.Lock("Night", true),
            ),
        ).run {
            fun from(source: String) = JsonObject(mapOf("source" to JsonPrimitive(source)))
            val direction =
                mapOf(
                    "pin.3" to from("message(pond, 23:10, \"Walking home\")"),
                    "pin.5" to from("moment(quay, 310, 4)"),
                )
            val pins = listOf(PinDef(pin, "The way home", "Tove, 23.10"), PinDef(clock, "The clock", "Ten to seven"))
            EpisodePack(header, ops, pins = pins, direction = direction)
        }

    /** The last line is his own, so he has all the time he wants before it. */
    private fun after(vararg inputs: Input): World =
        (inputs.toList() + Input.Send).fold(
            CheckedVm.run(evening, World.start(villageTitle, evening)).world,
        ) { world, input ->
            validStep(evening, world, input).world
        }

    /** While the last lines are still being shown the episode itself is over already. */
    private fun World.later(input: Input): World =
        assertNotNull(Vm.applyRecorded(evening, this, input).getOrNull()).world

    private fun morning(world: World): World {
        val next = pack(2, listOf(Op.Enter(OpContext.InThread(pond)), say("Hello", day(2, 8)), Op.Lock("Day", true)))
        return CheckedVm.run(next, World.start(villageTitle, next, assertNotNull(world.result).carry)).world
    }

    @Test
    fun theLineHeKeptIsTheEvidenceOfTheNextMorning() {
        assertTrue(morning(after()).inventory.pins.isEmpty())
        val kept = morning(after(Input.SavePin(pond, 1))).inventory
        assertEquals(setOf(pin), kept.pins.keys.toSet())
        assertEquals(setOf(offered), kept.playerPins.toSet())
    }

    /** Both evenings count their lines from one. What he kept last night must not pass for the line that stands there tonight. */
    @Test
    fun lastNightsLineIsNoEvidenceForTheOneInItsPlaceTonight() {
        val gate = PinId("P03")
        val source = mapOf("source" to JsonPrimitive("message(pond, 08:00, \"The gate\")"))
        val next =
            pack(
                2,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say("The gate is open", day(2, 8)),
                    Op.Grant(gate, GrantMode.MANUAL),
                    Op.Lock("Day", true),
                ),
            ).run {
                val pins = listOf(PinDef(gate, "The gate", "Open at eight"))
                EpisodePack(header, ops, pins = pins, direction = mapOf("pin.2" to JsonObject(source)))
            }

        fun kept(vararg tonight: Input): Set<PinId> {
            val carry = assertNotNull(after(Input.SavePin(pond, 1)).result).carry
            val start = CheckedVm.run(next, World.start(villageTitle, next, carry)).world
            val end =
                tonight.fold(
                    start,
                ) { world, input -> assertNotNull(Vm.applyRecorded(next, world, input).getOrNull()).world }
            return assertNotNull(end.result)
                .carry.inventory.pins.keys
                .toSet()
        }
        assertEquals(setOf(pin), kept(), "the line has the same number, and nobody kept it")
        assertEquals(setOf(pin, gate), kept(Input.SavePin(pond, 1)))
    }

    @Test
    fun whatHeLetGoAgainIsNotInTheBag() {
        val dropped = after(Input.SavePin(pond, 1), Input.DropPin(pond, 1))
        assertTrue(morning(dropped).inventory.pins.isEmpty())
        val late = after().later(Input.SavePin(pond, 1))
        assertEquals(
            setOf(pin),
            morning(late)
                .inventory.pins.keys
                .toSet(),
        )
        assertTrue(morning(late.later(Input.DropPin(pond, 1))).inventory.pins.isEmpty())
    }

    /** The clock can be read in nine pictures of the clip. The writer named the middle one. */
    @Test
    fun onePictureOfAClipIsEvidenceOfItsOwn() {
        for ((frame, counts) in listOf(305 to false, 306 to true, 314 to true, 315 to false)) {
            val kept = after(Input.SavePin(pond, 1, Moment(AssetId("quay"), frame)))
            assertEquals(
                if (counts) setOf(clock) else emptySet(),
                morning(kept)
                    .inventory.pins.keys
                    .toSet(),
                "$frame",
            )
        }
        val other = after(Input.SavePin(pond, 1, Moment(AssetId("counter"), 310)))
        assertTrue(morning(other).inventory.pins.isEmpty())
    }

    @Test
    fun anotherLineOrOnePictureOfThisOneIsNotTheEvidence() {
        for (input in listOf(Input.SavePin(pond, 2), Input.SavePin(pond, 1, Moment(AssetId("clip"), 4)))) {
            assertTrue(morning(after(input)).inventory.pins.isEmpty(), "$input")
        }
    }
}

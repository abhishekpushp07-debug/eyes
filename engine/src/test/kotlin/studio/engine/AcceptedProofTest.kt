package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Input
import studio.engine.vm.evidenceId
import studio.engine.world.AttemptState
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.script.model.ProofRules
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals

/** What proved something once still proves it, and whoever lost patience once has lost it, whatever the script says since. */
@Suppress("MagicNumber")
internal class AcceptedProofTest : UpdateRig() {
    private val others = listOf(pin("one"), pin("two"))
    private val ticket = pin("ticket")

    private fun pin(name: String) = PinDef(PinId(name), "It", "")

    /** The ticket is right. The two others are wrong, or not even [listed]. The grant of the ticket names a line. */
    private fun proof(
        line: String = "alpha",
        listed: Boolean = true,
    ): EpisodePack {
        val right = OptionDef("That", result = ChoiceResult.RIGHT, pins = listOf(ticket.id))
        val wrong =
            OptionDef("This", result = ChoiceResult.WRONG, pins = others.takeIf { listed }.orEmpty().map { it.id })
        val question =
            InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Which?", null, listOf(right, wrong))
        val pins = others + ticket
        val source = JsonPrimitive("message(${thread.id.value}, 10:00, \"$line\")")
        val ops = pins.map { Op.Grant(it.id, GrantMode.AUTO) } + Op.Ask(0)
        val plain = pack(listOf("alpha one", "beta two"), ops, listOf(question))
        return EpisodePack(
            plain.header,
            plain.ops,
            plain.interactions,
            pins = pins,
            direction = mapOf("pin.$TICKET" to JsonObject(mapOf("source" to source))),
        ).withHashes()
    }

    private fun counting(rules: ProofRules): TitlePack {
        val manifest =
            title.manifest.run { TitleManifest(id, name, version, engineApi, seasons = seasons, proof = rules) }
        return title.copy(manifest = manifest)
    }

    private fun shown(vararg pins: PinDef) = pins.map { Input.Present(0, it.id) }.toTypedArray()

    private fun saved(row: Int) = PlayerPin(thread.id, row, EPISODE)

    /** The ticket comes from another line since. His row stood for it when he showed it. */
    @Test
    fun aRowThatStoodForAPinStillDoes() {
        val inputs = arrayOf(Input.SavePin(thread.id, 1), Input.Present(0, saved(1)))
        readBack(proof("alpha"), proof("beta"), *inputs) { world, name ->
            val attempt = world.pending.attempt(0)
            assertEquals(listOf(ticket.id), attempt.pins.toList(), name)
            assertEquals(0, attempt.settled, name)
        }
    }

    @Test
    fun aRowThatStoodForNothingStillDoesNot() {
        val inputs = arrayOf(Input.SavePin(thread.id, 2), Input.Present(0, saved(2)), Input.Present(0, ticket.id))
        readBack(proof("alpha"), proof("beta"), *inputs) { world, name ->
            val attempt = world.pending.attempt(0)
            assertEquals(listOf(saved(2).evidenceId, ticket.id), attempt.pins.toList(), name)
            assertEquals(0, attempt.settled, name)
        }
    }

    /** Two of three are spent. By a count of two the question would have been closed before the right thing came. */
    @Test
    fun anotherCountMovesNoAnswer() {
        for (pack in listOf(proof(), proof(listed = false))) {
            for (patience in listOf(2, 9)) {
                val now = counting(ProofRules(patience = patience))
                readBack(pack, pack, *shown(others[0], others[1], ticket), titles = title to now) { world, name ->
                    assertEquals(0, world.pending.attempt(0).settled, "$name $patience")
                    assertEquals(1, world.patience.values.min(), "$name $patience")
                }
            }
        }
    }

    @Test
    fun whoeverWasOutOfPatienceStays() {
        val then = counting(ProofRules(patience = 1))
        for (pack in listOf(proof(), proof(listed = false))) {
            readBack(pack, pack, *shown(others[0]), titles = then to title) { world, name ->
                assertEquals(AttemptState.EXHAUSTED, world.pending.attempt(0).state, name)
            }
        }
    }

    @Test
    fun whatCostNothingStillCostsNothing() {
        val free = counting(ProofRules(unlistedCostsPatience = false))
        val strict = counting(ProofRules(patience = 1))
        val pack = proof(listed = false)
        readBack(pack, pack, *shown(others[0], ticket), titles = free to strict) { world, name ->
            assertEquals(
                1,
                world.patience.values
                    .toSet()
                    .size,
                "$name: he lost none with anybody",
            )
            assertEquals(0, world.pending.attempt(0).settled, name)
        }
    }

    private companion object {
        /** The place of its grant among the instructions. */
        const val TICKET = 5
        const val EPISODE = 1
    }
}

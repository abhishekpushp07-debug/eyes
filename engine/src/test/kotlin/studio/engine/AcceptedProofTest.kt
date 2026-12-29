package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Replayer
import studio.engine.vm.evidenceId
import studio.engine.vm.history
import studio.engine.world.AttemptState
import studio.engine.world.PlayerPin
import studio.engine.world.World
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
import kotlin.test.assertNotNull

/** What proved something once still proves it, and whoever lost patience once has lost it, whatever the script says since. */
@Suppress("MagicNumber")
internal class AcceptedProofTest : UpdateRig() {
    private val others = listOf(pin("one"), pin("two"))
    private val ticket = pin("ticket")

    private fun pin(name: String) = PinDef(PinId(name), "It", "")

    /** One is [right]. The two others are wrong, or not even [listed]. The grant of the ticket names a [line]. */
    private fun proof(
        line: String = "alpha",
        listed: Boolean = true,
        aside: Boolean = false,
        how: GrantMode = GrantMode.AUTO,
        right: PinDef = ticket,
    ): EpisodePack {
        val that = OptionDef("That", result = ChoiceResult.RIGHT, pins = listOf(right.id))
        val rest = (others + ticket - right).takeIf { listed }.orEmpty()
        val wrong = OptionDef("This", result = ChoiceResult.WRONG, pins = rest.map { it.id })
        val question = { resolve: Resolution ->
            InteractionDef(Presentation.PROOF, null, resolve, "Which?", null, listOf(that, wrong))
        }
        val questions = listOf(question(Resolution.PATIENCE), question(Resolution.OPTIONAL))
        val pins = others + ticket
        val source = JsonPrimitive("message(${thread.id.value}, 10:00, \"$line\")")
        val ops =
            others.map { Op.Grant(it.id, GrantMode.AUTO) } + Op.Grant(ticket.id, how) +
                listOf(Op.Ask(1)).filter { aside } +
                Op.Ask(0)
        val plain = pack(listOf("alpha one", "beta two"), ops, questions)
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

    /** The ticket comes from another line since. His row stood for it when he showed it, held or only on offer. */
    @Test
    fun aRowThatStoodForAPinStillDoes() {
        val inputs = arrayOf(Input.SavePin(thread.id, 1), Input.Present(0, saved(1)))
        for (how in GrantMode.entries) {
            readBack(proof("alpha", how = how), proof("beta", how = how), *inputs) { world, name ->
                val attempt = world.pending.attempt(0)
                assertEquals(listOf(ticket.id), attempt.pins.toList(), "$name $how")
                assertEquals(0, attempt.settled, "$name $how")
                assertEquals(how == GrantMode.AUTO, ticket.id in world.inventory, "$name $how")
            }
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

    /** A finished evening is read whatever its structure is by now. The thing that was wrong then is the right one today. */
    @Test
    fun whatFellToAnOptionStaysThere() {
        val now = proof(right = others[0])
        val (world, journal) = play(proof(), Input.Present(0, others[0].id), Input.Present(0, ticket.id))
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(title, proof(), result).record(CurrentEpisode(world.episode, "", "", journal = journal))
        val read = assertNotNull(ReplayCodes(title, now, result.copy(replay = codes)).journalOrNull())
        val again = assertNotNull(Replayer.history(now, World.start(title, now), read)).pending.attempt(0)
        assertEquals(listOf(others[0].id, ticket.id), again.pins.toList())
        assertEquals(0, again.settled)
    }

    /** Two of three are spent. By a count of two the question would have been closed before the right thing came. */
    @Test
    fun anotherCountMovesNoAnswer() {
        val byHand = shown(others[0], others[1], ticket)
        val fromTheList = arrayOf<Input>(Input.Choose(0, 1), Input.Choose(0, 1), Input.Choose(0, 0))
        for ((pack, inputs) in listOf(proof() to byHand, proof(listed = false) to byHand, proof() to fromTheList)) {
            for (patience in listOf(2, 9)) {
                val now = counting(ProofRules(patience = patience))
                readBack(pack, pack, *inputs, titles = title to now) { world, name ->
                    assertEquals(0, world.pending.attempt(0).settled, "$name $patience")
                    assertEquals(1, world.patience.values.min(), "$name $patience")
                }
            }
        }
    }

    @Test
    fun whoeverWasOutOfPatienceStays() {
        val then = counting(ProofRules(patience = 1))
        for (now in listOf(title, counting(ProofRules(unlistedCostsPatience = false)))) {
            for (pack in listOf(proof(), proof(listed = false))) {
                readBack(pack, pack, *shown(others[0]), titles = then to now) { world, name ->
                    assertEquals(AttemptState.EXHAUSTED, world.pending.attempt(0).state, name)
                }
            }
        }
    }

    /** Two questions to one person are open. The first wrong thing takes the patience, the second finds none left. */
    @Test
    fun whoeverHasNoPatienceLeftEndsTheNextQuestionToo() {
        val then = counting(ProofRules(patience = 1))
        for (listed in listOf(true, false)) {
            val pack = proof(listed = listed, aside = true)
            val inputs = arrayOf(Input.Present(1, others[0].id), Input.Present(0, others[1].id))
            readBack(pack, pack, *inputs, titles = then to title) { world, name ->
                val states = listOf(1, 0).map { world.pending.attempt(it).state }
                assertEquals(listOf(AttemptState.EXHAUSTED, AttemptState.EXHAUSTED), states, "$name $listed")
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

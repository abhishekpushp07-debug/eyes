package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.kernel.FlagId
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** Each witness must pass on its control. Only a failed story assertion can kill the mutant. */
internal class RuleMutationTest {
    private val original = sample(referenceId, FIRST)

    @Test
    fun retryMadeFinal() {
        val mutant = original.rewrite { it.flip(Resolution.RETRY, Resolution.COMMIT) }
        detect(E1Route.LEAVE, mutant)
    }

    @Test
    fun committedMistakeLeftOpen() {
        val mutant = original.rewrite { it.flip(Resolution.COMMIT, Resolution.RETRY) }
        detect(E1Route.SHOWED_FIRST, mutant)
    }

    @Test
    fun chargingForNearMisses() {
        val mutant =
            original.rewrite { choice ->
                choice.options { if (it.result == ChoiceResult.PARTIAL) it.change(result = ChoiceResult.WRONG) else it }
            }
        detect(E1Route.UNOPENED, mutant)
    }

    @Test
    fun freeUnlistedPins() {
        val title = original.first
        val codec = TitleManifest.serializer()
        val manifest = Json.encodeToJsonElement(codec, title.manifest).jsonObject
        val proof = manifest["proof"]?.jsonObject.orEmpty() + ("unlistedCostsPatience" to JsonPrimitive(false))
        val changed = JsonObject(manifest + ("proof" to JsonObject(proof)))
        val mutant = title.copy(manifest = Json.decodeFromJsonElement(codec, changed)) to original.second
        detect(E1Route.EXHAUSTED, mutant)
    }

    @Test
    fun missingRetryPenalty() {
        // E1 has no flagged wrong retry. Give its file question the same penalty as a real later retry.
        val penalty =
            sample(referenceId, THIRD)
                .second.interactions
                .filter { it.resolve == Resolution.RETRY }
                .flatMap { it.options }
                .first { it.result == ChoiceResult.WRONG && it.flags.isNotEmpty() }
                .flags
                .first()
        val control = original.penalties(listOf(penalty))
        val mutant = control.penalties(emptyList())
        assertNotEquals(control, mutant)
        filePenalty(control, penalty)
        assertFailsWith<AssertionError>("File penalty") { filePenalty(mutant, penalty) }
    }

    private fun filePenalty(
        fixture: EngineFixture,
        penalty: FlagId,
    ) {
        scenario(referenceId, FIRST, { _, _ -> fixture }) {
            for (choice in pack.interactions) {
                sendAll()
                if (choice.resolve == Resolution.RETRY) {
                    val wrong = choice.options.first { it.result == ChoiceResult.WRONG }
                    choose(choice.prompt, wrong.label)
                    expectBlockedOn(choice.prompt)
                    expectFlags(penalty.value)
                    return@scenario
                }
                choose(choice.prompt, choice.options.first().label)
            }
            error("No retry question in Episode 1")
        }
    }

    private fun detect(
        route: E1Route,
        mutant: EngineFixture,
    ) {
        assertNotEquals(original, mutant)
        playEpisodeOne(route, original)
        assertFailsWith<AssertionError>(route.name) { playEpisodeOne(route, mutant) }
    }

    private fun EngineFixture.penalties(flags: List<FlagId>): EngineFixture =
        rewrite { choice ->
            if (choice.resolve != Resolution.RETRY) {
                choice
            } else {
                choice.options {
                    if (it.result == ChoiceResult.WRONG) it.change(flags = flags) else it
                }
            }
        }

    private fun EngineFixture.rewrite(change: (InteractionDef) -> InteractionDef): EngineFixture {
        val pack = second
        val choices = pack.interactions.map(change)
        return first to
            EpisodePack(
                pack.header,
                pack.ops,
                choices,
                pack.pages,
                pack.pins,
                pack.places,
                pack.assets,
                pack.direction,
            )
    }

    private fun InteractionDef.flip(
        from: Resolution,
        to: Resolution,
    ): InteractionDef =
        if (resolve != from) this else InteractionDef(present, tool, to, prompt, anchor, options, closesAt)

    private fun InteractionDef.options(change: (OptionDef) -> OptionDef): InteractionDef =
        InteractionDef(present, tool, resolve, prompt, anchor, options.map(change), closesAt)

    private fun OptionDef.change(
        result: ChoiceResult = this.result,
        flags: List<FlagId> = this.flags,
    ): OptionDef = OptionDef(label, say, result, pins, targets, flags, meters, outcome)

    private companion object {
        const val FIRST = 1
        const val THIRD = 3
    }
}

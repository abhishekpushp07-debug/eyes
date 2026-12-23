package studio.script.cli

import studio.kernel.FlagId
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DiffTest {
    @Test
    fun distinguishesFourSaveOutcomesFromMini() {
        val source =
            assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
        val episodes = checkSeason(source, source.manifest.seasons.single()).episodes.map { it.pack }
        val episode = episodes.first()
        val later = episodes.drop(FIRST_EPISODE)
        val message = episode.ops.filterIsInstance<Op.Say>().first { it.body is Body.Text }
        val word = message.copy(body = Body.Text("Reworded"))
        val text = replace(episode, ops = episode.ops.map { if (it === message) word else it })
        val structure = replace(episode, ops = episode.ops + word)
        val breaking = replace(episode, interactions = episode.interactions.map(::renameCarry))

        assertEquals(DiffKind.SAME, Diff.compare(episode, episode, later))
        assertEquals(DiffKind.TEXT, Diff.compare(episode, text, later))
        assertEquals(DiffKind.STRUCTURE, Diff.compare(episode, structure, later))
        assertEquals(DiffKind.BREAKING, Diff.compare(episode, breaking, later))
    }

    private fun renameCarry(interaction: InteractionDef): InteractionDef =
        InteractionDef(
            interaction.present,
            interaction.tool,
            interaction.resolve,
            interaction.prompt,
            interaction.anchor,
            interaction.options.map { option ->
                OptionDef(
                    option.label,
                    option.say,
                    option.result,
                    option.pins,
                    option.targets,
                    option.flags.map { if (it.value == "KEPT") FlagId("SAVED") else it },
                    option.meters,
                    option.outcome,
                )
            },
            interaction.closesAt,
        )

    private fun replace(
        pack: EpisodePack,
        ops: List<Op> = pack.ops,
        interactions: List<InteractionDef> = pack.interactions,
    ): EpisodePack =
        EpisodePack(
            pack.header.copy(contentHash = ""),
            ops,
            interactions,
            pack.pages,
            pack.pins,
            pack.places,
            pack.assets,
        )

    private companion object {
        const val FIRST_EPISODE = 1
    }
}

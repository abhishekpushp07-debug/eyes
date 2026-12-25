package studio.script.cli

import studio.kernel.FlagId
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.StructureHash
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DiffTest {
    private val source =
        assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
    private val episodes = checkSeason(source, source.manifest.seasons.single()).episodes.map { it.pack }
    private val episode = episodes.first()

    @Test
    fun distinguishesFourSaveOutcomesFromMini() {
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

    @Test
    fun identifiesTheFileAndQuestionEvenWhenOnlyLabelsMove() {
        fun version(vararg labels: String): EpisodePack {
            val options = labels.mapIndexed { i, label -> OptionDef(label, targets = listOf(Target.Pick(i))) }
            val choice = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, options)
            return replace(episode, interactions = episode.interactions + choice)
        }
        val old = version("Gate", "Desk")
        val new = version("Desk", "Gate")
        assertEquals(StructureHash.of(old), StructureHash.of(new))
        assertEquals(DiffKind.BREAKING, Diff.compare(old, new, emptyList()))
        val line = Diff.describe("s1" to FIRST_EPISODE, old, new, emptyList())
        assertTrue("BREAKING" in line && "s1/e01.pack" in line && "question ${old.interactions.size}" in line)
    }

    @Test
    fun insertingAnAnswerOrQuestionOnlyRestartsTheEpisodeWhenCarryKeepsItsMeaning() {
        val later = episodes.drop(FIRST_EPISODE)
        val flag = FlagId("KEPT")
        val index = episode.interactions.indexOfFirst { ask -> ask.options.any { flag in it.flags } }
        val ask = episode.interactions[index]
        val existingLabel = ask.options.first { flag in it.flags }.label
        for (label in listOf("An extra answer", existingLabel)) {
            val moreAnswers = withOptions(ask, listOf(OptionDef(label)) + ask.options)
            val insertedAnswer =
                replace(episode, interactions = episode.interactions.map { if (it === ask) moreAnswers else it })
            assertEquals(DiffKind.STRUCTURE, Diff.compare(episode, insertedAnswer, later))
        }

        for (prompt in listOf("An extra question?", ask.prompt)) {
            val moreQuestions = episode.interactions.toMutableList()
            val newQuestion = withOptions(ask, ask.options.reversed().map { OptionDef(it.label) }, prompt)
            moreQuestions.add(index, newQuestion)
            val insertedQuestion = replace(episode, interactions = moreQuestions)
            assertEquals(DiffKind.STRUCTURE, Diff.compare(episode, insertedQuestion, later))
        }
    }

    @Test
    fun retimingAMessageUsesThePhoneStructureHash() {
        val old = episode.ops.filterIsInstance<Op.Say>().first()
        val changed = old.copy(at = assertNotNull(old.at) + MINUTE)
        val timed = replace(episode, ops = episode.ops.map { if (it === old) changed else it })
        assertEquals(StructureHash.of(episode), StructureHash.of(timed))
        assertEquals(DiffKind.TEXT, Diff.compare(episode, timed, emptyList()))
    }

    private fun renameCarry(interaction: InteractionDef): InteractionDef =
        withOptions(
            interaction,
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
        )

    private fun withOptions(
        interaction: InteractionDef,
        options: List<OptionDef>,
        prompt: String = interaction.prompt,
    ): InteractionDef =
        InteractionDef(
            interaction.present,
            interaction.tool,
            interaction.resolve,
            prompt,
            interaction.anchor,
            options,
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
        const val MINUTE = 1L
    }
}

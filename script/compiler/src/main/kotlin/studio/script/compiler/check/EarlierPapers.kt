package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.story.StoryTable
import studio.script.model.story.recordIn

/** The registers of the ledger go on with whoever has them. Any other lies only in the pack of its own episode. */
internal object EarlierPapers : SeasonCheck {
    /** Every later pack gets the rows. An earlier one would give them away. */
    fun keep(
        input: SeasonInput,
        papers: List<ReadPaper>,
        into: MadeTables,
    ) {
        val packs = input.episodes.map { it.pack }
        for (paper in papers.distinctBy { it.log }) {
            val home = packs.single { it.header.episode == paper.episode }
            val rows = home.direction[paper.log.recordIn(home.header)] ?: continue
            for (pack in packs.filter { it.header.episode > paper.episode }) {
                val table = StoryTable(paper.log.recordIn(pack.header), JsonObject.serializer(), picture = true)
                into.put(pack.header.episode, table, rows)
            }
        }
    }

    /** A question about a page that would have no lines on the phone. */
    override fun check(input: SeasonInput): List<Problem> {
        val files =
            input.source
                .fileDeclarations()
                .getOrNull()
                ?.files
                .orEmpty()
        return input.episodes.flatMap { episode ->
            episode.sources.refs.mapIndexedNotNull { pc, ref ->
                val asked = (episode.pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content
                val file = files.find { asked == "log(${it.id.value})" } ?: return@mapIndexedNotNull null
                if (input.episodes.any { episode.has(file.link.value, it) }) return@mapIndexedNotNull null
                val message = "'${file.id.value}' is of an earlier episode. Name it as a [[paper]] in book/ledger.toml"
                invalid(ref, message, ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT)
            }
        }
    }

    private fun LoweredEpisode.has(
        register: String,
        home: LoweredEpisode,
    ): Boolean {
        val origin = home.pack.header.run { FileOrigin(season, episode) }
        return FileContent.Log(register, origin).recordIn(pack.header) in pack.direction
    }
}

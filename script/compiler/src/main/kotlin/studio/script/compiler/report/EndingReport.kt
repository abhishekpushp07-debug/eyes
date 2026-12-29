package studio.script.compiler.report

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Hash
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.endings
import studio.script.compiler.check.EndingFault
import studio.script.compiler.check.EndingProof
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.TitleSource
import studio.script.model.story.EndingTable

/** Whether every road of a title has its one ending. */
public class EndingReport(
    private val source: TitleSource,
    seasons: List<CheckedSeason>,
) {
    private val proofs: List<Pair<EndingTable, EndingProof>> =
        seasons.mapNotNull { season ->
            val input = SeasonInput(source, season.tree, season.episodes, season.books)
            input.endings()?.getOrNull()?.let { it to EndingProof.of(input, it) }
        }

    /** One line for each ending, for the writer. */
    public val lines: List<String> =
        proofs.flatMap { (table, proof) ->
            table.endings.map {
                "${it.id} \"${it.name}\" on ${proof.roads[it.id] ?: NONE} of ${proof.seen} kinds of road"
            }
        }

    /**
     * For the gate of the season, in the form of P75.02: names and numbers, no word of the story. [index] is the
     * `index.json` of the build that this is said about.
     */
    public fun json(index: ByteArray): String {
        val form =
            Form(
                source.manifest.id.value,
                Hash.sha256(index).hex,
                proofs.sumOf { (_, proof) -> proof.seen },
                proofs.flatMap { (table, proof) -> proof.faults.map { row(it, table.after) } },
                proofs.flatMap { (_, proof) -> proof.roads.map { (id, roads) -> "roads_$id" to roads } }.toMap(),
            )
        return Json.encodeToString(form) + "\n"
    }

    private fun row(
        fault: EndingFault,
        after: Int,
    ) = Row("ending", fault.id, after, fault.what.name.lowercase())

    @Serializable
    private class Form(
        val title: String,
        val hash: String,
        val seen: Int,
        val faults: List<Row>,
        val numbers: Map<String, Int>,
    )

    @Serializable
    private class Row(
        val kind: String,
        val id: String,
        val episode: Int,
        val what: String,
    )

    private companion object {
        const val NONE = 0
    }
}

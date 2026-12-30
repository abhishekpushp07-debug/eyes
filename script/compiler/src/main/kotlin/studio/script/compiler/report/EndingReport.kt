package studio.script.compiler.report

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Hash
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.endings
import studio.script.compiler.check.EndingFault
import studio.script.compiler.check.EndingProof
import studio.script.compiler.check.LastScene
import studio.script.compiler.check.LastScenes
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.read.TitleSource
import studio.script.model.story.EndingTable

/** Whether every road of a title has its one ending. */
public class EndingReport(
    private val source: TitleSource,
    seasons: List<CheckedSeason>,
) {
    private val proofs: List<Triple<SeasonInput, EndingTable, EndingProof>> =
        seasons.mapNotNull { season ->
            val input = SeasonInput(source, season.tree, season.episodes, season.books)
            input.endings()?.getOrNull()?.let { Triple(input, it, EndingProof.of(input, it)) }
        }

    /** For the writer: on how many roads each ending comes, and what the last evening shows there and nowhere else. */
    public fun page(): String =
        buildString {
            appendLine("# How it ends · ${source.manifest.name}")
            for ((input, table, proof) in proofs) {
                val scenes =
                    LastScenes
                        .of(input, table)
                        ?.scenes
                        .orEmpty()
                        .groupBy { it.ending }
                for (ending in table.endings) {
                    val roads = "${proof.roads[ending.id] ?: NONE} of ${proof.seen} kinds of road"
                    appendLine("\n**${ending.id}** \"${ending.name}\" · $roads")
                    scenes[ending].orEmpty().forEach { appendLine("- ${it.said(table.after)}") }
                }
            }
        }

    private fun LastScene.said(evening: Int) =
        "e$evening line ${ref.line} · $place · ${if (length == ONE) "1 row" else "$length rows"} · ${words ?: "no words"}"

    /**
     * For the gate of the season, in the form of P75.02: names and numbers, no word of the story. [index] is the
     * `index.json` of the build that this is said about, and [engine] what `season_reports.py --engine` says of the engine.
     */
    public fun json(
        index: ByteArray,
        engine: String,
    ): String {
        val form =
            Form(
                "endings",
                source.manifest.id.value,
                Hash.sha256(index).hex,
                engine,
                proofs.sumOf { (_, table) -> table.endings.size },
                proofs.flatMap { (_, table, proof) -> proof.faults.map { row(it, table.after) } },
                proofs.flatMap { (_, _, proof) -> proof.numbers() }.toMap(),
            )
        return Json.encodeToString(form) + "\n"
    }

    private fun row(
        fault: EndingFault,
        after: Int,
    ) = Row("ending", fault.id, after, fault.what.name.lowercase())

    /** The kinds of road of all endings together, then of each. */
    private fun EndingProof.numbers() = listOf("roads" to seen) + roads.map { (id, some) -> "roads_$id" to some }

    @Serializable
    private class Form(
        val report: String,
        val title: String,
        val hash: String,
        val engine: String,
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
        const val ONE = 1
    }
}

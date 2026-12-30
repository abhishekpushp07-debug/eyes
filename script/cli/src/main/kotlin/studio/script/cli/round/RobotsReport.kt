package studio.script.cli.round

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** What a round needs of the report that the robots leave as [FILE]. The file itself may hold more. */
internal data class RobotsReport(
    val title: String,
    val through: Int,
    /** [RoundTitle.digest] of what they played, so that nobody can hold up the report of another build. */
    val digest: String,
    val findings: List<RoundFinding>,
) {
    /** Why this is no report of a [round] that ends after episode [last], or nothing when it is one. */
    fun notOf(
        round: RoundTitle,
        last: Int,
    ): String? =
        when {
            title != round.released.folder.pack.manifest.id.value -> "is of another title"
            through != last -> "is of another build: the robots stopped after episode $through"
            digest != round.digest -> "is of another build: the title was changed after the robots had played it"
            else -> null
        }

    /** The part of the file that [read] reads. */
    fun json(): JsonObject =
        buildJsonObject {
            put("title", title)
            put("through", through)
            put("digest", digest)
            put("findings", buildJsonArray { findings.forEach { add(it.json()) } })
        }

    private fun RoundFinding.json() =
        buildJsonObject {
            put("clears", clears.name.lowercase())
            put("says", says)
        }

    companion object {
        const val FILE = "through.json"

        /** Nothing for a file in which a field is missing or is not what it should be: that is no report. */
        fun read(text: String): RobotsReport? =
            try {
                val file = Json.parseToJsonElement(text).jsonObject
                RobotsReport(
                    file.getValue("title").jsonPrimitive.content,
                    file.getValue("through").jsonPrimitive.int,
                    file.getValue("digest").jsonPrimitive.content,
                    file.getValue("findings").jsonArray.map(::finding),
                )
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: NoSuchElementException) {
                null
            }

        private fun finding(row: JsonElement): RoundFinding {
            val said = row.jsonObject
            val clears = Clears.entries.first { it.name.lowercase() == said.getValue("clears").jsonPrimitive.content }
            return RoundFinding(clears, said.getValue("says").jsonPrimitive.content)
        }
    }
}

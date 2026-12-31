package studio.script.compiler.report

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import studio.kernel.Hash
import studio.script.compiler.emit.Lack
import studio.script.compiler.emit.Look
import studio.script.compiler.emit.Need

/** What is missing, for the gate of the season and in the form of P75.02: ids and numbers, no word of the story. */
public object MissingReport {
    private val plain = Regex("[A-Za-z0-9][A-Za-z0-9_.:/#-]*")
    private val odd = Regex("[^A-Za-z0-9-]+")

    /** [index] is the `index.json` of the build that this is said about. A file of it was seen if the sources still give the same one. */
    public fun of(
        title: String,
        engine: String,
        index: ByteArray,
        look: Look,
    ): JsonObject {
        val build = Json.parseToJsonElement(index.decodeToString()).jsonObject
        val files =
            build.getValue("files").jsonArray.map {
                it.jsonObject
                    .getValue("sha256")
                    .jsonPrimitive.content
            }
        return buildJsonObject {
            put("title", title)
            put("hash", Hash.sha256(index).hex)
            put("engine", engine)
            put("seen", files.count(look.digests::contains))
            putJsonArray("faults") { look.needs.forEach { need -> need.lacks.forEach { add(row(need, it)) } } }
            putJsonObject("numbers") {
                put("needs", look.needs.size)
                put("ready", look.needs.count { it.lacks.isEmpty() })
            }
        }
    }

    private fun row(
        need: Need,
        lack: Lack,
    ) = buildJsonObject {
        put("kind", need.kind)
        // A file that somebody has named with a sentence is found by its line.
        put("id", need.id.takeIf(plain::matches) ?: "line:${need.place.line}")
        put("episode", need.episode)
        // `season_reports.py` takes plain names only, and one that is not makes it refuse the whole report.
        put(
            "what",
            MissingPage.short
                .getValue(lack)
                .replace(odd, "_")
                .trim('_'),
        )
    }
}

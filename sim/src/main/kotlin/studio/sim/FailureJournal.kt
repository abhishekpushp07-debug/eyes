package studio.sim

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import studio.engine.vm.Input
import java.nio.file.Files
import java.nio.file.Path

private val previous = ListSerializer(ListSerializer(Input.serializer()))

/** Keep the earlier episodes in a single header so stepping and undoing still work one input per line. */
internal fun writeFailure(
    path: Path,
    failure: FailedRun<Input>?,
) {
    if (failure == null) {
        Files.deleteIfExists(path)
        return
    }
    val header =
        buildJsonObject {
            put("episode", failure.episode)
            put("run", failure.run)
            put("seed", failure.seed)
            put("earlier", Json.encodeToJsonElement(previous, failure.journals.dropLast(FIRST)))
        }
    Files.newBufferedWriter(path).use { writer ->
        writer.appendLine(header.toString())
        for (input in failure.journal) writer.appendLine(Json.encodeToString(Input.serializer(), input))
    }
}

internal fun readEarlier(
    header: String,
    episode: Int,
): List<List<Input>> {
    val fields = Json.parseToJsonElement(header).jsonObject
    require(fields["episode"]?.jsonPrimitive?.int == episode)
    requireNotNull(fields["seed"]?.jsonPrimitive?.long)
    val earlier = Json.decodeFromJsonElement(previous, requireNotNull(fields["earlier"]))
    require(earlier.size == episode.dec())
    return earlier
}

private const val FIRST = 1

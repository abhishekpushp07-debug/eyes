package studio.script.compiler.report

/** From the lowered episode and resolved overrides, never from the bytes under test. */
internal data class EpisodeEvidence(
    val tools: List<String?>,
    val events: Map<Int, Pair<String, Map<String, String>>>,
    val choices: Map<Int, Pair<Int, String>>,
)

internal data class FileGrant(val file: String, val pin: String, val mode: String)

internal fun checkedEpisode(root: Map<String, *>, evidence: EpisodeEvidence): Map<String, *> {
    val interactions = if ("interactions" in root) root["interactions"] as List<*> else emptyList<Any>()
    require(interactions.size == evidence.tools.size)
    val rows = interactions.mapIndexed { index, item ->
        val row = item as Map<*, *>
        require("tool" in row && row["tool"] == evidence.tools[index])
        row - "tool"
    }
    val ops = (root["ops"] as List<*>).toMutableList()
    for ((pc, expected) in evidence.events) {
        val op = ops[pc] as Map<*, *>
        val event = op["event"] as Map<*, *>
        val fields = event["fields"] as Map<*, *>
        require(op["type"] == "sys" && event["kind"] == expected.first)
        require("date" in fields && fields == expected.second)
        ops[pc] = op + ("event" to (event + ("fields" to (fields - "date"))))
    }
    val projected = root + ("interactions" to rows) + ("ops" to ops)
    if (evidence.choices.isEmpty()) return projected
    val direction = (root["direction"] as Map<*, *>).toMutableMap()
    for ((pc, expected) in evidence.choices) {
        val op = ops[pc] as Map<*, *>
        val key = "choice.$pc"
        val block = direction[key] as Map<*, *>
        require(op["type"] == "ask" && op["interaction"] == expected.first)
        require(expected.first in rows.indices && block["tool"] == expected.second)
        direction[key] = block - "tool"
    }
    return projected + ("direction" to direction)
}

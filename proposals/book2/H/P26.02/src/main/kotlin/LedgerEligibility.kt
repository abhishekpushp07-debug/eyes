/** Structural check after parsing, in addition to the gate's report and evidence checks. */
internal object LedgerEligibility {
    class Definition(val id: String, val kinds: Set<String>, val dependencies: List<String> = emptyList())
    data class Row(val id: String, val status: String, val proof: String = "")

    private val checks = setOf("BUILD", "DOC", "SIM", "JVM", "SHOT", "DEV", "LIVE")
    private val pending = mapOf("pending-live" to "LIVE", "pending-device" to "DEV")
    private val artifact = Regex(
        """(?i)\b[\w-]+\.(?:png|jpe?g|webp|gif|mp4|webm|mov|pdf|csv|tsv|jsonl?|xml|html?|md|txt|log|zip|""" +
            """trace|perfetto-trace|gz|xlsx|wav|ogg|m4a)(?![\p{L}\p{N}\p{M}\p{Cf}_/\\-]|\.+[\p{L}\p{N}\p{M}\p{Cf}_])""",
    )

    fun validate(books: Iterable<List<Definition>>, rows: List<Row>) {
        val known = mutableMapOf<String, Definition>()
        for (book in books) for (item in book) {
            require(item.id.isNotBlank() && known.put(item.id, item) == null) { "${item.id}: invalid or duplicate ID" }
            require(item.kinds.isNotEmpty() && checks.containsAll(item.kinds)) { "${item.id}: invalid checks" }
        }
        val seen = mutableSetOf<String>()
        val credited = mutableSetOf<String>()
        for ((id, status, proof) in rows) {
            require(seen.add(id)) { "$id: duplicate row" }
            val item = requireNotNull(known[id]) { "$id: unknown pocket" }
            when (status) {
                "blocked", "waiting" -> continue
                "done" -> if (item.kinds.any { it in pending.values }) {
                    require(artifact.containsMatchIn(proof)) { "$id: name the DEV or LIVE artefact" }
                }
                else -> {
                    val kind = requireNotNull(pending[status]) { "$id: unknown status" }
                    require(kind in item.kinds) { "$id: $status requires a $kind check" }
                }
            }
            credited.add(id)
        }

        val visited = mutableSetOf<String>()
        val path = mutableSetOf<String>()
        val visit = DeepRecursiveFunction<String, Unit> { id ->
            require(path.add(id)) { "$id: dependency cycle" }
            for (dependency in known.getValue(id).dependencies) {
                require(dependency in credited) { "$id: missing credit for $dependency" }
                if (dependency !in visited) callRecursive(dependency)
            }
            path.remove(id)
            visited.add(id)
        }
        for (id in credited) if (id !in visited) visit(id)
    }
}

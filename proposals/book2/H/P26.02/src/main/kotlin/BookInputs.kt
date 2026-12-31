import java.nio.file.Files
import java.nio.file.Path

/** Call inside consume. Supply the build's JsonSlurper and planned task paths. */
internal fun bookInputs(
    docs: Path,
    parseIndex: (Path) -> Any?,
    tasksFor: (id: String, module: String, test: String) -> Set<String>,
): ProducerSwitch.Inputs {
    val records = ledgerRecords(Files.readString(docs.resolve("ledger.csv")))
    require(records.firstOrNull() == listOf("id", "status", "commit", "date", "checks", "notes")) {
        "Unexpected ledger header"
    }
    val rows = records.drop(1).map { fields ->
        require(fields.size == 6 && fields[4].isNotBlank()) { "${fields.firstOrNull()}: malformed ledger row" }
        LedgerEligibility.Row(fields[0], fields[1], fields[4] + "\n" + fields[5])
    }
    val credited = rows.filter { it.status in setOf("done", "pending-live", "pending-device") }
        .mapTo(hashSetOf()) { it.id }
    val indexes = Files.newDirectoryStream(docs, "book*").use { dirs ->
        dirs.map { it.resolve("pockets.json") }.filterNot { Files.notExists(it) }.sorted()
    }
    for (book in listOf("book1", "book2")) {
        require(docs.resolve(book).resolve("pockets.json") in indexes) { "Missing index for $book" }
    }
    val books = indexes.map { index ->
        val entries = parseIndex(index) as? List<*>
        require(!entries.isNullOrEmpty()) { "Invalid pocket list in $index" }
        entries.map { entry ->
            require(entry is Map<*, *>) { "Invalid pocket in $index" }
            val id = entry["id"] as? String ?: error("Missing id in $index")
            fun list(key: String) = requireNotNull(entry[key] as? List<*>) { "$id: missing $key" }
            fun names(key: String) = list(key).map {
                require(it is String && it.isNotBlank()) { "$id: invalid $key" }
                it
            }
            val module = requireNotNull(entry["module"] as? String) { "$id: missing module" }
            val kinds = list("checks").map {
                requireNotNull((it as? Map<*, *>)?.get("kind") as? String) { "$id: invalid check" }
            }
            val tests = names("tests")
            val bindings = if (id !in credited) emptyMap() else tests.associateWith { test ->
                tasksFor(id, module, test).toSet().also { require(it.isNotEmpty()) { "$id: no producer for $test" } }
            }
            LedgerEligibility.Definition(id, kinds.toSet(), names("deps"), module, tests, bindings)
        }
    }
    val plan = if (books.any { book -> book.any { "LIVE" in it.kinds } }) {
        try {
            Files.readString(docs.resolve("book2/pending-live.md"))
        } catch (_: java.nio.file.NoSuchFileException) {
            // Let eligibility report invalid status first, then identify every missing LIVE section.
            ""
        }
    } else ""
    return ProducerSwitch.Inputs(books, rows, plan)
}

// Parse evidence as CSV before selecting fields so quoted notes cannot shift the proof columns.
private fun ledgerRecords(csv: String): List<List<String>> {
    val text = csv.replace("\r\n", "\n")
    val rows = mutableListOf<List<String>>()
    var i = 0
    while (i < text.length) {
        val row = mutableListOf<String>()
        fun invalid(column: Int = row.size + 1) = "Invalid ledger.csv record ${rows.size + 1}, column $column"
        while (true) {
            if (text.getOrNull(i) == '"') {
                i++
                val field = StringBuilder()
                while (true) {
                    val end = text.indexOf('"', i)
                    require(end >= 0) { invalid() }
                    field.append(text, i, end)
                    i = end + 1
                    if (text.getOrNull(i) != '"') break
                    field.append('"')
                    i++
                }
                row.add(field.toString())
            } else {
                val start = i
                while (i < text.length && text[i] != ',' && text[i] != '\n') {
                    require(text[i] != '"' && text[i] != '\r') { invalid() }
                    i++
                }
                row.add(text.substring(start, i))
            }
            if (i == text.length) break
            val separator = text[i++]
            if (separator == '\n') break
            require(separator == ',') { invalid(row.size) }
        }
        rows.add(row)
    }
    return rows
}

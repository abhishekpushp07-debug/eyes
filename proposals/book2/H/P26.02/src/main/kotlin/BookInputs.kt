import java.nio.file.Files
import java.nio.file.Path

/** Call inside consume. Supply the build's JsonSlurper, readCsv and planned task paths. */
internal fun bookInputs(
    docs: Path,
    parseIndex: (Path) -> Any?,
    readCsv: (String) -> List<List<String>>,
    tasksFor: (id: String, module: String, test: String) -> Set<String>,
): ProducerSwitch.Inputs {
    val records = readCsv(Files.readString(docs.resolve("ledger.csv")))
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
    val plan = if (rows.any { it.status == "pending-live" }) {
        Files.readString(docs.resolve("book2/pending-live.md"))
    } else ""
    return ProducerSwitch.Inputs(books, rows, plan)
}

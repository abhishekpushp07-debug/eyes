import java.nio.file.Files
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookInputsTest {
    @get:Rule val temp = TemporaryFolder()
    private val header = "id,status,commit,date,checks,notes"
    private fun entry(id: String, kind: String, deps: List<String> = emptyList(), vararg tests: String) =
        mapOf("id" to id, "module" to ":m", "checks" to listOf(mapOf("kind" to kind)),
            "deps" to deps, "tests" to tests.toList())

    private fun load(
        ledger: String,
        books: List<List<Map<String, Any>>>,
        paths: Set<String> = emptySet(),
    ): ProducerSwitch.Inputs {
        val docs = temp.newFolder().toPath()
        Files.writeString(docs.resolve("ledger.csv"), "$header\n$ledger")
        books.forEachIndexed { n, _ ->
            val dir = Files.createDirectory(docs.resolve("book${n + 1}"))
            Files.writeString(dir.resolve("pockets.json"), n.toString())
            if (n == 1) Files.writeString(dir.resolve("pending-live.md"), "## P26.01 — Check\nMeasure the count.")
        }
        return bookInputs(docs, { books[Files.readString(it).toInt()] }, { csv ->
            csv.lines().map { it.split(',') }
        }) { id, module, test ->
            check(id == "P26.01" && module == ":m" && test == "Case")
            paths
        }
    }

    private val first = listOf(entry("P01.01", "BUILD"))
    private val second = listOf(entry("P26.01", "JVM", listOf("P01.01"), "Case"), entry("P26.02", "DOC"))
    private val ledger = "P01.01,done,,,ok,\nP26.01,done,,,ok,"

    @Test fun allIndexesFeedOneProducerBoundUnion() {
        val third = listOf(entry("P26.03", "DOC", listOf("P26.01")))
        val data = load(ledger + "\nP26.03,done,,,ok,", listOf(first, second, third), setOf(":m:release"))
        LedgerEligibility.validate(data.books, data.rows, setOf(":m:release" to "x.Case"))
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEligibility.validate(data.books, data.rows, setOf(":m:debug" to "x.Case"))
        }
    }

    @Test fun noImplicitProducerOrPartialBaseline() {
        assertThrows(IllegalArgumentException::class.java) { load(ledger, listOf(first, second)) }
        assertThrows(IllegalArgumentException::class.java) { load(ledger, listOf(first)) }
    }

    @Test fun pendingLiveReadsInstructionsAndKeepsTheDependency() {
        val books = listOf(first, listOf(entry("P26.01", "LIVE"), entry("P26.02", "DOC", listOf("P26.01"))))
        val data = load("P26.01,pending-live,,,ok,\nP26.02,done,,,ok,", books)
        LedgerEligibility.validate(data.books, data.rows)
        validateLivePlan(data.rows, data.livePlan)
        val bad = load("P26.02,pending-live,,,ok,", books)
        val failure = assertThrows(IllegalArgumentException::class.java) {
            LedgerEligibility.validate(bad.books, bad.rows)
        }
        check("P26.02" in failure.message.orEmpty())
    }

    @Test fun evidenceMustComeFromChecksOrNotes() {
        val books = listOf(first, listOf(entry("P26.01", "DEV")))
        val good = load("P26.01,done,,,ok,result.png", books)
        LedgerEligibility.validate(good.books, good.rows)
        val bad = load("P26.01,done,result.png,,ok,", books)
        assertThrows(IllegalArgumentException::class.java) { LedgerEligibility.validate(bad.books, bad.rows) }
    }
}

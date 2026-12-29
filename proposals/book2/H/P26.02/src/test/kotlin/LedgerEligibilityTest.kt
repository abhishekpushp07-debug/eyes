import LedgerEligibility.Definition
import LedgerEligibility.Row
import LedgerEligibility.validate
import org.junit.Test

class LedgerEligibilityTest {
    private val legacy = (1..625).map { Definition("old$it", setOf("JVM")) }
    private val first = Definition("new1", setOf("LIVE"), listOf("old625"))
    private val second = Definition("new2", setOf("BUILD", "DOC"), listOf("new1"))
    private val books = listOf(legacy, listOf(first, second))
    private val prior = legacy.map { Row(it.id, "done") }
    private val rows = prior + Row("new1", "pending-live") + Row("new2", "done")

    private fun rejects(id: String, block: () -> Unit) {
        val failure = runCatching(block).exceptionOrNull()
        check(failure is IllegalArgumentException && failure.message.orEmpty().contains(id))
    }

    @Test fun unionAndWrongKind() {
        validate(books, rows)
        rejects("new2") { validate(books, rows.dropLast(1) + Row("new2", "pending-live")) }
        rejects("new1") { validate(books, prior + Row("new1", "pending-device")) }
    }

    @Test fun dependencyAndDuplicates() {
        rejects("old625") { validate(books, rows.filterNot { it.id == "old625" }) }
        rejects("new1") { validate(books + listOf(listOf(first)), rows) }
        rejects("new2") { validate(books, rows + rows.last()) }
        rejects("new1") { validate(books, prior + Row("new1", "waiting") + rows.last()) }
    }

    @Test fun pendingCannotHideCycle() {
        val self = Definition("loop", setOf("DEV"), listOf("loop"))
        rejects("loop") { validate(listOf(listOf(self)), listOf(Row("loop", "pending-device"))) }
    }

    @Test fun proofForBothKinds() {
        for (kind in listOf("DEV", "LIVE")) {
            val index = listOf(listOf(Definition("owner", setOf(kind))))
            for (bad in listOf("all passed", "proof.png.tmp")) {
                rejects("owner") { validate(index, listOf(Row("owner", "done", bad))) }
            }
            validate(index, listOf(Row("owner", "done", "see capture.png")))
        }
    }
}

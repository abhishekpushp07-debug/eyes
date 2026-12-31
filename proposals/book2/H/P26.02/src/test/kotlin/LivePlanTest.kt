import LedgerEligibility.Definition
import LedgerEligibility.Row
import ProducerSwitch.Inputs
import org.junit.Test

class LivePlanTest {
    private val rows = listOf(Row("P26.11", "pending-live"), Row("P26.12", "pending-live"))
    private val books = listOf(rows.map { Definition(it.id, setOf("LIVE")) })
    private val first = "## P26.11 — Counter\n\nRecord the count in count.csv.\n"
    private val second = "## P26.12 — Display\n\nSave the result screen as view.png.\n"

    @Test fun consumeReadsBothSectionsAtSelection() {
        val task = Any()
        val path = ":sample:test"
        val run = ProducerSwitch().open(listOf(ProducerSwitch.Producer(path, task, listOf("ok"))))
        check(run.beforeRead(task, path) && run.result(task, path, "ok", true))
        check(run.drained(task, path, ProducerSwitch.Outcome.FRESH, listOf(ProducerSwitch.Leaf("ok", true))))
        var applied = false
        val error = runCatching {
            run.consume({ Inputs(books, rows, first) }) { applied = true }
        }.exceptionOrNull()
        check(error is IllegalArgumentException && "P26.12" in error.message.orEmpty())
        check(!run.consume({ Inputs(books, rows, first + second) }) { applied = true })
        check(!applied)
    }

    @Test fun acceptsAdditionalPlannedSectionsAndWindowsLines() {
        val extra = "## P26.13 — Future\nRecord a count.\n"
        validateBookLivePlan(books, (second + extra + first).replace("\n", "\r\n"))
        validateBookLivePlan(listOf(listOf(Definition("P26.11", setOf("DEV")))), "")
    }

    @Test fun duplicateOrEmptySectionCannotBorrowInstructions() {
        for (bad in listOf(first + first, first.substringBefore('\n') + "\n  \n", "See P26.11\n", "")) {
            val error = runCatching { validateBookLivePlan(books, bad + second) }.exceptionOrNull()
            check(error is IllegalArgumentException && "P26.11" in error.message.orEmpty())
        }
    }

    @Test fun hiddenContentIsNotAnInstruction() {
        for (bad in listOf("<script>\n$first</script>\n", first.substringBefore('\n') + "\n[ref]: count.csv\n")) {
            check(runCatching { validateBookLivePlan(books, bad + second) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun examplesAndCommentsAreNotSteps() {
        for (bad in listOf("```\n$first```\n", "<!--\n$first-->\n", "~~~\n$first~~~\n")) {
            check(runCatching { validateBookLivePlan(books, bad + second) }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}

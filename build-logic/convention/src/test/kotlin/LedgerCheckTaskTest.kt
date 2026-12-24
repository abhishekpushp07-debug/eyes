import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LedgerCheckTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun waitingPreservesEvidenceButNeverGivesDependencyCredit() {
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        val task = project.tasks.create("verifyLedger", LedgerCheckTask::class.java)
        val ledger = temporary.newFile("ledger.csv")
        val index = temporary.newFile("index.json")
        task.root.set(temporary.root)
        task.index.set(index)
        task.ledger.set(ledger)
        index.writeText(
            """[{"id":"P14.01","module":":ui:phone","deps":[],"tests":[]},
               {"id":"P14.02","module":":ui:phone","deps":["P14.01"],"tests":[]}]""",
        )
        ledger.writeText("id,status,commit,date,checks,notes\nP14.01,waiting,,,navigation checks,review open\n")
        task.verify()
        ledger.appendText("P14.02,done,,,test passed,\n")
        val failure = assertThrows(GradleException::class.java) { task.verify() }
        assertTrue(failure.message.orEmpty().contains("P14.02 needs P14.01"))
    }
}

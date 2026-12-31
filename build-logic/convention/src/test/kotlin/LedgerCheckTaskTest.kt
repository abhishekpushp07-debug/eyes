import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val HEADER = "id,status,commit,date,checks,notes\n"

class LedgerCheckTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        project.tasks.create("verifyLedger", LedgerCheckTask::class.java).apply {
            root.set(temporary.root)
            // The real one, so that a mark that is taken out of it is missed here.
            marks.set(File("../../docs/book3/marks.csv").absoluteFile)
        }
    }

    @Test
    fun waitingPreservesEvidenceButNeverGivesDependencyCredit() {
        val ledger = temporary.newFile("ledger.csv")
        val index = temporary.newFile("index.json")
        task.indexes.from(index)
        task.ledgers.from(ledger)
        index.writeText(
            """[{"id":"P14.01","module":":ui:phone","deps":[],"tests":[]},
               {"id":"P14.02","module":":ui:phone","deps":["P14.01"],"tests":[]}]""",
        )
        ledger.writeText("${HEADER}P14.01,waiting,,,navigation checks,review open\n")
        task.verify()
        ledger.appendText("P14.02,done,,,test passed,\n")
        val failure = assertThrows(GradleException::class.java) { task.verify() }
        assertTrue(failure.message.orEmpty().contains("P14.02 needs P14.01"))
    }

    @Test
    fun aDonePocketStandsOnWhatIsConfirmedAndNotOnBuiltBlockedWaitingOrMissing() {
        books()
        assertEquals(emptyList<String>(), problems("s02" to "P52.02,done", "s03" to "P53.02,done"))
        for (mark in listOf("pending-device", "pending-live", "pending-story", "pending-build")) {
            assertEquals(mark, emptyList<String>(), problems("s02" to "P52.01,$mark", "s03" to "P53.01,done"))
        }
        for (mark in listOf("built", "blocked", "waiting", "back", "open")) {
            val found = problems("s02" to "P52.01,$mark", "s03" to "P53.01,done")
            assertEquals(listOf("P53.01 needs P52.01, which is $mark"), found)
        }
        assertEquals(listOf("P53.01 needs P52.01, which is missing"), problems("s03" to "P53.01,done"))
    }

    /** Phase 52 stands on phase 14, whose row lies in the ledger of the first two books. */
    @Test
    fun whatStandsInAnotherBookIsAskedForThereToo() {
        books()
        assertEquals(emptyList<String>(), problems("ledger" to "P14.01,pending-device", "s02" to "P52.02,done"))
        for (mark in listOf("blocked", "waiting")) {
            val found = problems("ledger" to "P14.01,$mark", "s02" to "P52.02,done")
            assertEquals(listOf("P52.02 needs P14.01, which is $mark"), found)
        }
    }

    /** A slip in this table would open the gate for every row at once, and no row would look wrong. */
    @Test
    fun aTableOfMarksThatIsNotWholeIsRefused() {
        books()
        val table = temporary.newFile("marks.csv")
        task.marks.set(table)
        val whole = "mark,check,ground,needs\ndone,,yes,\nbuilt,,no,a yes\n"
        table.writeText(whole)
        assertEquals(emptyList<String>(), problems("s02" to "P52.01,built"))
        val wrong =
            mapOf(
                whole.replace("check,ground", "ground,check") to "marks.csv must start with mark,check,ground,needs",
                "${whole}built,,yes,nobody\n" to "marks.csv: built stands there twice",
                whole.replace("built,,no", "built,,No") to "marks.csv: built needs four fields, and yes or no in the third",
                whole.replace(",a yes", "") to "marks.csv: built needs four fields, and yes or no in the third",
            )
        for ((text, reason) in wrong) {
            table.writeText(text)
            val refusal = assertThrows(text, IllegalArgumentException::class.java) { problems("s02" to "P52.01,built") }
            assertEquals(reason, refusal.message)
        }
    }

    @Test
    fun aCrewKeepsOnlyItsOwnPhases() {
        books()
        val twice = problems("s02" to "P52.02,done", "s03" to "P52.02,done")
        assertEquals(listOf("P52.02 belongs in s02.csv, not in s03.csv", "P52.02 is in s02.csv and in s03.csv"), twice)
        val foreign = problems("s02" to "P14.01,done")
        assertEquals(listOf("P14.01 belongs in ledger.csv, not in s02.csv"), foreign)
        assertEquals(listOf("P52.09 is not in pockets.json"), problems("s02" to "P52.09,done"))
    }

    @Test
    fun anOpenMarkNamesACheckThatIsReallyOpen() {
        books()
        val found = problems("s03" to "P53.01,pending-live")
        assertEquals(listOf("P53.01 is pending-live, but no check of it is [LIVE]"), found)
    }

    /** `done` is a promise to everybody who builds on it, and what only a phone or the story can show is not kept yet. */
    @Test
    fun nothingIsDoneWhileACheckIsOpen() {
        val index = temporary.newFile("one.json")
        task.indexes.from(index)
        task.evidence.set(false)
        for ((kind, mark) in mapOf("DEV" to "pending-device", "LIVE" to "pending-live", "STORY" to "pending-story")) {
            val checks = """"checks":[{"kind":"JVM","text":"runs"},{"kind":"$kind","text":"seen"}]"""
            val order = """"module":":engine","deps":[],"tests":["PhoneTest"],$checks"""
            index.writeText("""[{"id":"P14.01",$order},{"id":"P52.01",$order}]""")
            assertEquals(listOf("P52.01 is done with a check [$kind]: write $mark"), problems("s02" to "P52.01,done"))
            assertEquals(emptyList<String>(), problems("s02" to "P52.01,$mark"))
            assertEquals(kind, emptyList<String>(), problems("ledger" to "P14.01,done"))
        }
    }

    /** `## P66.20 [STORY] Episode 7: ...` waits for the story, though its one check is a [SIM]. */
    @Test
    fun whatTheHeadingWaitsForIsOpenToo() {
        val index = temporary.newFile("one.json")
        task.indexes.from(index)
        task.evidence.set(false)
        fun order(tier: String) =
            """"tier":"$tier","module":":sim","deps":[],"tests":["WalkTest"],"checks":[{"kind":"SIM","text":"ends"}]"""
        index.writeText("""[{"id":"P14.01",${order("STORY")}},{"id":"P52.01",${order("STORY")}},{"id":"P52.02",${order("U")}}]""")
        assertEquals(emptyList<String>(), problems("s02" to "P52.01,pending-story"))
        assertEquals(listOf("P52.01 is done with a check [STORY]: write pending-story"), problems("s02" to "P52.01,done"))
        assertEquals(emptyList<String>(), problems("s02" to "P52.02,done"))
        assertEquals(listOf("P52.02 is pending-story, but no check of it is [STORY]"), problems("s02" to "P52.02,pending-story"))
    }

    @Test
    fun theFirstBookKeepsItsFourMarks() {
        books()
        assertEquals(emptyList<String>(), problems("ledger" to "P14.01,pending-device"))
        for (mark in listOf("built", "pending-live", "pending-story", "pending-build")) {
            assertThrows(mark, IllegalArgumentException::class.java) { problems("ledger" to "P14.01,$mark") }
        }
        assertThrows(IllegalArgumentException::class.java) { problems("s02" to "P52.01,finished") }
    }

    @Test
    fun pendingCheckIsRefusedWithTheWordToWrite() {
        books()
        fun refusal(row: Pair<String, String>) =
            assertThrows(IllegalArgumentException::class.java) { problems(row) }.message
        assertEquals("P52.01: pending-check is no mark, write built", refusal("s02" to "P52.01,pending-check"))
        assertEquals("P14.01: invalid ledger status", refusal("ledger" to "P14.01,pending-check"))
    }

    @Test
    fun aCrewWithTooManyUnconfirmedPocketsIsWarnedAndNotRefused() {
        fun built(phase: Int, count: Int) = (1..count).associate { "P$phase.0$it" to "built" }
        val allowed = built(phase = 51, MOST_BUILT) + built(phase = 53, MOST_BUILT) + ("P51.06" to "done")
        assertEquals(emptyList<String>(), unconfirmed(allowed))
        // Phases 51 and 55 are one crew's.
        val warning = "s01.csv holds 6 built, more than 5: stop building and check"
        assertEquals(listOf(warning), unconfirmed(allowed + built(phase = 55, count = 1)))
        val rows = built(phase = 52, MOST_BUILT + 1).keys
        val index = rows.joinToString(",", "[", "]") { """{"id":"$it","module":"","deps":[],"tests":[]}""" }
        val ledger = rows.joinToString("", HEADER) { "$it,built,,,ok,\n" }
        task.indexes.from(temporary.newFile("one.json").apply { writeText(index) })
        task.ledgers.from(temporary.newFile("s02.csv").apply { writeText(ledger) })
        task.verify()
    }

    @Test
    fun aDoneCheckOfJvmOrSimNeedsATestInItsOrder() {
        val index = temporary.newFile("one.json")
        task.indexes.from(index)
        for ((kind, wrong) in mapOf("JVM" to true, "SIM" to true, "DOC" to false)) {
            val check = """"module":":engine","deps":[],"tests":[],"checks":[{"kind":"$kind","text":"runs"}]"""
            index.writeText("""[{"id":"P14.01",$check},{"id":"P52.01",$check}]""")
            val found = listOf("P52.01 is done, but its order names no test for [$kind]").filter { wrong }
            assertEquals(found, problems("s02" to "P52.01,done"))
            assertEquals(emptyList<String>(), problems("s02" to "P52.01,built"))
        }
    }

    /** Only a test that ran in a module of its pocket and did not fail bears a done row out. */
    @Test
    fun aResultThatFailedWasSkippedOrLiesElsewhereProvesNothing() {
        val index = temporary.newFile("one.json")
        index.writeText(
            """[{"id":"P14.01","module":"titles","deps":[],"tests":[]},
               {"id":"P52.01","module":":engine","deps":[],"tests":["PhoneTest"]}]""",
        )
        task.indexes.from(index)
        fun found(module: String, vararg cases: String): List<String> {
            val report = temporary.root.resolve("$module/build/test-results/test/TEST-PhoneTest.xml")
            val body = cases.joinToString("") { """<testcase classname="a.PhoneTest" name="b">$it</testcase>""" }
            report.apply { parentFile.mkdirs() }.writeText("<t>$body</t>")
            task.reports.setFrom(report)
            return problems("s02" to "P52.01,done")
        }
        val missing = listOf("P52.01: missing JUnit result for PhoneTest in :engine")
        val failed = listOf("P52.01: PhoneTest failed")
        assertEquals(emptyList<String>(), found("engine", ""))
        assertEquals(emptyList<String>(), found("engine", "<skipped/>", ""))
        assertEquals(missing, found("engine", "<skipped/>"))
        assertEquals(missing, found("engine"))
        assertEquals(missing, found("sim", ""))
        for (fault in listOf("<failure/>", "<error/>")) assertEquals(failed, found("engine", "", fault))
    }

    @Test
    fun aLedgerThatIsNotWholeIsRefused() {
        val index = temporary.newFile("one.json")
        index.writeText("""[{"id":"P52.01","module":":engine","deps":[],"tests":[]}]""")
        val ledger = temporary.newFile("s02.csv")
        task.indexes.from(index)
        task.ledgers.from(ledger)
        val good = "P52.01,built,,,ok,\n"
        val wrong =
            mapOf(
                HEADER.replace("checks,notes", "notes,checks") + good to "s02.csv must start with",
                "" to "s02.csv must start with",
                "$HEADER$good$good" to "P52.01: duplicate ledger entry",
                HEADER + good.replace("ok", " ") to "P52.01: checks may not be empty",
                HEADER + good.replace("ok", "ok, twice") to "P52.01: expected six ledger fields",
                HEADER + good.replace("ok", "\"ok") to "Unterminated quoted field",
            )
        ledger.writeText(HEADER + good)
        task.verify()
        for ((text, reason) in wrong) {
            ledger.writeText(text)
            val refusal = assertThrows(text, IllegalArgumentException::class.java) { task.verify() }
            assertTrue(refusal.message.orEmpty(), refusal.message.orEmpty().startsWith(reason))
        }
    }

    @Test
    fun aTestCountsInEveryModuleThatTheHeadOrTheFilesName() {
        val file = "surfaces/src/main/kotlin/A.kt"
        val index = temporary.newFile("one.json")
        task.indexes.from(index)
        fun found(head: String, folder: String): List<String> {
            index.writeText(
                """[{"id":"P14.01","module":"titles","deps":[],"tests":[]},
                   {"id":"P52.01","module":"$head","deps":[],"files":["$file"],"tests":["PhoneTest"]}]""",
            )
            val report = temporary.root.resolve("$folder/build/test-results/test/TEST-PhoneTest.xml")
            report.apply { parentFile.mkdirs() }.writeText("""<t><testcase classname="a.PhoneTest" name="b"/></t>""")
            task.reports.setFrom(report)
            return problems("s02" to "P52.01,done")
        }
        val two = listOf(":engine :sim" to "engine", ":engine, :sim" to "sim")
        val one = listOf(":engine:" to "engine", ":engine" to "surfaces", "titles" to "kernel")
        val build = listOf(":build-logic", "build-logic").map { it to "build-logic/convention" }
        for ((head, folder) in two + one + build) {
            assertEquals(head, emptyList<String>(), found(head, folder))
        }
        val missing = "P52.01: missing JUnit result for PhoneTest in"
        for (head in listOf(":engine :sim", ":build-logic", "build-logic", "titles, :sim")) {
            assertEquals(listOf("$missing $head"), found(head, "kernel"))
        }
    }

    @Test
    fun aJoinChecksTheRowsAndLeavesTheReportsToTheWholeGate() {
        val index = temporary.newFile("one.json")
        index.writeText(
            """[{"id":"P52.01","module":":engine","deps":[],"tests":["PhoneTest"]},
               {"id":"P52.02","module":":engine","deps":["P52.03"],"tests":["PhoneTest"]}]""",
        )
        val ledger = temporary.newFile("s02.csv").apply { writeText("${HEADER}P52.01,done,,,ok,\nP52.02,done,,,ok,\n") }
        task.indexes.from(index)
        task.ledgers.from(ledger)
        val whole = assertThrows(GradleException::class.java) { task.verify() }.message.orEmpty().lines()
        assertEquals(3, whole.size)
        assertTrue("P52.01: missing JUnit result for PhoneTest in :engine" in whole)
        task.evidence.set(false)
        val join = assertThrows(GradleException::class.java) { task.verify() }
        assertEquals("P52.02 needs P52.03, which is missing", join.message)
    }

    private fun books() {
        val first = temporary.newFile("one.json")
        first.writeText("""[{"id":"P14.01","module":":ui:phone","deps":[],"tests":[]}]""")
        val third = temporary.newFile("three.json")
        val open = listOf("DEV", "LIVE", "STORY").joinToString { """{"kind":"$it","text":"open"}""" }
        third.writeText(
            """[{"id":"P52.01","module":":engine","deps":["P14.01"],"tests":[],"checks":[$open]},
               {"id":"P52.02","module":":engine","deps":["P14.01"],"tests":[],"checks":[]},
               {"id":"P53.01","module":":engine","deps":["P52.01"],"tests":[],"checks":[]},
               {"id":"P53.02","module":":engine","deps":["P52.02"],"tests":[],"checks":[]}]""",
        )
        task.indexes.from(first, third)
    }

    // Book 1's row always stands there, so that a missing prerequisite is the one under test.
    private fun problems(vararg rows: Pair<String, String>): List<String> {
        val all = if (rows.any { "P14.01" in it.second }) rows.toList() else rows.toList() + ("ledger" to "P14.01,done")
        val files =
            all.map { (name, row) ->
                temporary.root.resolve("$name.csv").apply { writeText("$HEADER$row,,,checked,\n") }
            }
        task.ledgers.setFrom(files)
        return runCatching { task.verify() }.exceptionOrNull()?.let {
            if (it is GradleException) it.message.orEmpty().lines() else throw it
        }.orEmpty()
    }
}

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
        withPlan: Boolean = true,
        plan: String? = null,
    ): ProducerSwitch.Inputs {
        val docs = temp.newFolder().toPath()
        Files.writeString(docs.resolve("ledger.csv"), "$header\n$ledger")
        books.forEachIndexed { n, _ ->
            val dir = Files.createDirectory(docs.resolve("book${n + 1}"))
            Files.writeString(dir.resolve("pockets.json"), n.toString())
            if (n == 1 && withPlan) {
                Files.writeString(dir.resolve("pending-live.md"), plan ?: """
                    ## P26.01 — Check
                    Record the count in count.csv.
                    ## P26.02 — Capture
                    Save the final screen as proof.png.
                """.trimIndent())
            }
        }
        return bookInputs(docs, { books[Files.readString(it).toInt()] }) { id, module, test ->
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
        validateBookLivePlan(data.books, data.livePlan)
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
    @Test fun realCsvAndDrainedTaskCoverBothBooks() {
        val ids = (1..25).flatMap { phase ->
            (1..25).map { number -> "P${phase.toString().padStart(2, '0')}.${number.toString().padStart(2, '0')}" }
        }
        val books = listOf(ids.map { entry(it, "BUILD") }, listOf(
            entry("P26.01", "JVM", listOf("P25.25"), "Case"),
            entry("P26.02", "LIVE", listOf("P26.01")),
        ))
        val rows = ids.joinToString("\r\n") { "$it,done,,,ok," } +
            "\r\nP26.01,done,,,ok,\r\nP26.02,done,,,\"2, verified\",\"signed \"\"copy\"\"\r\nproof.png\""
        val task = Any()
        val path = ":m:test"
        val producer = ProducerSwitch.Producer(path, task, listOf(reportId("m.Case", "run")))
        TaskReports(ProducerSwitch(), listOf(producer), temp.root.toPath()).use { run ->
            checkNotNull(run.start(task, path))
            val leaf = Any()
            check(run.beforeTest(task, path, leaf, "m.Case", "run"))
            check(run.afterTest(task, path, leaf, true))
            val xml = """
                <testsuite tests="1" skipped="0" failures="0" errors="0">
                <testcase classname="m.Case" name="run"/></testsuite>
            """.trimIndent()
            run.writeReport(task, path) { it.write(xml.toByteArray()) }
            check(run.finish(task, path, ProducerSwitch.Outcome.FRESH))
            var count = 0
            check(run.complete(true, { load(rows, books, setOf(path)) }) {
                count = it.size
                check(it.last().proof == "2, verified\nsigned \"copy\"\nproof.png")
            })
            check(count == 627)
        }
    }

    @Test fun malformedQuotingCannotChangeStatusOrEvidence() {
        for (field in listOf("do\"\"ne", "\"done\"x", "\"done", "done\r")) {
            val failure = assertThrows(IllegalArgumentException::class.java) {
                load("P01.01,$field,,,ok,", listOf(first, second))
            }
            check("record 2, column 2" in failure.message.orEmpty())
        }
    }

    @Test fun missingPlanCannotMaskAnInvalidLiveClaimAfterTaskCompletion() {
        val books = listOf(first, listOf(entry("P26.01", "LIVE"), entry("P26.02", "DOC")))
        for (invalid in listOf(true, false)) {
            val task = Any()
            val path = ":m:test"
            val rows = "P26.01,pending-live,,,ok," + if (invalid) "\nP26.02,pending-live,,,ok," else ""
            val run = ProducerSwitch().open(listOf(ProducerSwitch.Producer(path, task, listOf("case"))))
            check(run.beforeRead(task, path) && run.result(task, path, "case", true))
            check(run.drained(task, path, ProducerSwitch.Outcome.FRESH, listOf(ProducerSwitch.Leaf("case", true))))
            val failure = assertThrows(IllegalArgumentException::class.java) {
                run.consume({ load(rows, books, withPlan = false) }) { error("unexpected credit") }
            }
            val expected = if (invalid) "P26.02: pending-live requires a LIVE check" else "P26.01: missing LIVE"
            check(expected in failure.message.orEmpty())
            check(!run.consume({ error("second read") }) { error("retry") })
        }
    }

    @Test fun liveInstructionsFollowDefinitionsEvenWithoutPendingLiveRows() {
        val mixed = entry("P26.01", "DEV") +
            ("checks" to listOf(mapOf("kind" to "DEV"), mapOf("kind" to "LIVE")))
        val books = listOf(first, listOf(mixed))
        for (suffix in listOf("", "\nP26.01,pending-device,,,ok,", "\nP26.01,done,,,ok,record.png")) {
            for (present in listOf(false, true)) {
                val task = Any()
                val path = ":m:test"
                val run = ProducerSwitch().open(listOf(ProducerSwitch.Producer(path, task, listOf("case"))))
                check(run.beforeRead(task, path) && run.result(task, path, "case", true))
                check(run.drained(task, path, ProducerSwitch.Outcome.FRESH, listOf(ProducerSwitch.Leaf("case", true))))
                var applied = false
                fun consume() = run.consume({
                    load("P01.01,done,,,ok,$suffix", books, withPlan = present)
                }) { applied = true }
                if (present) {
                    check(consume() && applied)
                } else {
                    val error = assertThrows(IllegalArgumentException::class.java) { consume() }
                    check("P26.01: missing LIVE" in error.message.orEmpty())
                    check(!applied && !consume())
                }
            }
        }
    }

    @Test fun guideMentionsAndLookalikeHeadingsCannotCompleteThePlan() {
        val ids = (1..12).map { "P26." + it.toString().padStart(2, '0') }
        val books = listOf(first, ids.map { entry(it, "LIVE") })
        val guide = "## P26.01 — Upload\nSave the result as upload.png. Also see P26.02 in the guide.\n"
        val rest = ids.drop(1).joinToString("") { "## $it — Capture\nRecord the count in count.csv.\n" }

        fun verify(plan: String, missing: List<String>) {
            val task = Any()
            val path = ":m:test"
            val run = ProducerSwitch().open(listOf(ProducerSwitch.Producer(path, task, listOf("case"))))
            check(run.beforeRead(task, path) && run.admit(task, path, "case"))
            check(run.result(task, path, "case", true))
            check(run.drained(task, path, ProducerSwitch.Outcome.FRESH, listOf(ProducerSwitch.Leaf("case", true))))
            var effects = 0
            fun consume() = run.consume({
                load("P01.01,done,,,ok,", books, plan = plan)
            }) { effects++ }
            if (missing.isEmpty()) {
                check(consume() && effects == 1)
            } else {
                val error = assertThrows(IllegalArgumentException::class.java) { consume() }
                check(error.message == missing.joinToString() + ": missing LIVE instructions")
                check(effects == 0)
            }
            check(!consume())
        }

        val other = guide.replace(" — ", " · ")
        verify(other, ids)
        verify(guide, ids.drop(1))
        verify(other + rest, ids.take(1))
        verify(guide + rest, emptyList())
    }
}

package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.StoryInstant
import studio.script.model.DateForms
import studio.script.model.DateRecognizer
import studio.script.compiler.bind.ClockLanesBinding as Clock
import studio.script.compiler.bind.FoundArtifactBinding as Found

class FoundArtifactBindingTest {
    private val common = listOf("audio", "info", "file")
    private fun lookup(rows: List<String>): (Int, Int) -> List<String> = { d, m ->
        if (d == 29 && m == 2) rows else emptyList()
    }

    private fun bind(
        date: String = "date(29, 2)",
        min: Int = 3,
        options: List<List<String>> = listOf(emptyList(), emptyList()),
        second: List<String> = common,
    ) = Found.bind(date, min, options, mapOf("a" to lookup(common + "pin"), "b" to lookup(second)))

    @Test fun leapDayPerPath() {
        val report = bind()
        assertNull(report.error)
        assertEquals(Found.Query(29, 2, true), report.query)
        assertEquals(mapOf("a" to common + "pin", "b" to common), report.items)
    }

    @Test fun repeatedMentionsCannotPadOneShortPath() {
        val report = bind(second = listOf("audio", "audio", "file"))
        assertNull(report.query)
        assertEquals("BIND_FOUND_TOO_FEW", report.error)
        assertEquals(listOf("audio", "file"), report.items["b"])
        assertEquals(common + "pin", report.items["a"])
    }

    @Test fun noVacuousProof() {
        assertEquals("BIND_FOUND_TOO_FEW", bind(min = 0).error)
        assertEquals("BIND_FOUND_TOO_FEW", Found.bind<String>("date(1,1)", 1, listOf(emptyList()), emptyMap()).error)
        assertEquals("BIND_FOUND_TOO_FEW", bind("date(2,9)").error)
    }

    @Test fun invalidDatesNeverCallLookup() {
        for (bad in listOf("date(30,2)", "date(1,13)", "date(0,1)", "date(1,1)x", "date(1)")) {
            val paths = mapOf<String, (Int, Int) -> List<Int>>("a" to { _, _ -> error("invalid lookup") })
            assertEquals("BIND_FOUND_DATE", Found.bind(bad, 1, listOf(emptyList()), paths).error)
        }
    }

    @Test fun mixedOptionsRequireTargetsOnEveryPath() {
        assertEquals(Found.Query(29, 2, false), bind(options = listOf(emptyList(), listOf("file"))).query)
        assertEquals("BIND_FOUND_TARGET", bind(options = listOf(listOf("pin"), emptyList())).error)
        assertEquals("BIND_FOUND_OPTIONS", bind(options = emptyList()).error)
    }

    @Test fun reportOwnsItsRows() {
        val rows = common.toMutableList()
        val report = bind(" date( 29 , 02 ) ", second = rows)
        rows.clear()
        assertEquals(common, report.items["b"])
    }

    @Test fun reconvergingPathsKeepDistinctRevealsAndStopBeforeAnswer() {
        data class Step(val node: Int, val visible: List<String>)
        val report = Found.bindReachable(
            "date(29,2)", 3, listOf(emptyList()), Step(0, common.take(2)), 6,
            atQuestion = { it.node == 2 },
            successors = { step ->
                when (step.node) {
                    0 -> listOf(Step(1, common), Step(9, common), Step(1, step.visible))
                    1 -> listOf(step.copy(node = 2))
                    9 -> emptyList()
                    else -> error("visited a future reveal")
                }
            },
            lookup = { step, day, month -> lookup(step.visible)(day, month) },
        )
        assertEquals(mapOf("0/0" to common, "2/0" to common.take(2)), report.items)
        assertEquals("BIND_FOUND_TOO_FEW", report.error)
        assertNull(report.query)
    }

    @Test fun budgetCannotApproveAnIncompleteReport() {
        val report = Found.bindReachable(
            "date(29,2)", 3, listOf(emptyList()), 0, 8,
            atQuestion = { it == 1 },
            successors = { listOf(1, 0) },
            lookup = { _, _, _ -> common },
        )
        assertEquals("BIND_FOUND_INCOMPLETE", report.error)
        assertNull(report.query)
        assertEquals(emptyMap<String, List<String>>(), report.items)
    }

    @Test fun iterativeWalkChecksOptionsAtDeepAndImmediateQuestions() {
        fun walk(start: Int) = Found.bindReachable(
            "date(29,2)", 3, listOf(listOf("info")), start, 10001,
            atQuestion = { it == 0 },
            successors = { listOf(it - 1) },
            lookup = { _, _, _ -> common },
        )
        assertEquals(mapOf("entry" to common), walk(0).items)
        assertEquals(Found.Query(29, 2, false), walk(10000).query)
    }

    private val early = StoryInstant(10)
    private val late = StoryInstant(25)
    private fun timed(
        interval: Clock.Time,
        second: Clock.Mark,
        targets: List<String> = emptyList(),
    ) = Found.bindReachable(
        "date(29,2)", 3, listOf(targets), 0, 3,
        atQuestion = { it != 0 },
        successors = { listOf(1, 2) },
        lookup = { _, day, month -> lookup(common)(day, month) },
        intervals = listOf(interval),
        marks = { path, row ->
            when (row) {
                "audio" -> listOf(Clock.Mark(null, early))
                "file" -> listOf(if (path == 1) Clock.Mark(1, late) else second)
                else -> emptyList()
            }
        },
    )

    @Test fun intervalAndPointOptionsAreNotDeductions() {
        val dot = Clock.Mark(1, late)
        for (time in listOf(Clock.Time(early, late), Clock.Time(late))) {
            assertEquals(Found.Query(29, 2, false), timed(time, dot).query)
        }
        assertEquals("BIND_FOUND_TARGET", timed(Clock.Time(late), dot, listOf("missing")).error)
    }

    @Test fun identicalHitsOnAnotherBranchCannotLendAnEndpoint() {
        val rejected = timed(Clock.Time(early, late), Clock.Mark(1, early, late))
        assertNull(rejected.query)
        assertEquals("BIND_TIME_NOT_ON_AXIS", rejected.error)
        assertEquals(mapOf("0" to common, "1" to common), rejected.items)
    }

    @Test fun reverseIntervalCannotBindEvenWithBothDots() {
        val report = timed(Clock.Time(late, early), Clock.Mark(1, late))
        assertNull(report.query)
        assertEquals("BIND_CLOCK_RANGE", report.error)
    }

    private val dates = DateRecognizer(DateForms(mapOf("Feb" to 2), listOf("/"), listOf("ko")))

    @Test fun foundRowsFollowDisplayedYearThenReverseRevealOrderAndCountAnItemOnce() {
        val fields = listOf(
            "bare" to "29 ko", "paper" to "29/2", "recent" to "29/2/2024, 29 ko",
            "first" to "29 Feb 2016", "second" to "29/02/2016", "paper" to "29/2/2020",
            "undated" to "29 Feb", "invalid" to "29/2/2019", "other" to "29/3",
        )
        assertEquals(
            listOf("second", "first", "paper", "recent", "undated", "bare"),
            Found.revealedItems(dates, fields, 29, 2),
        )
        assertEquals(emptyList<String>(), Found.revealedItems(dates, fields, 29, 1))
    }

    @Test fun reconvergingBranchesCannotPoolTextOrBorrowAMonth() {
        val base = listOf("a" to "29 ko", "b" to "29 ko", "c" to "29", "d" to "Feb")
        val result = Found.bindReachable(
            "date(29,2)", 3, listOf(emptyList()), 0, 4,
            atQuestion = { it > 0 },
            successors = { listOf(1, 2, 3) },
            lookup = { branch, day, month ->
                val visible = when (branch) {
                    1 -> base + ("c" to "29 Feb 2016")
                    2 -> base + ("a" to "29/2") + ("a" to "29/2/2020")
                    else -> base
                }
                Found.revealedItems(dates, visible, day, month)
            },
        )
        assertNull(result.query)
        assertEquals("BIND_FOUND_TOO_FEW", result.error)
        assertEquals(mapOf("0" to listOf("c", "b", "a"), "1" to listOf("a", "b"), "2" to emptyList()), result.items)
    }
}

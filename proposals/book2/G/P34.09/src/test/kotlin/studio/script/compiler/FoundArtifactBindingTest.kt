package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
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
}

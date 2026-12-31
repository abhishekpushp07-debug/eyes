package studio.script.compiler.report

import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

class PackFieldsTest {
    private val title = byteArrayOf(1)
    private val episode = byteArrayOf(2)
    private val files = mapOf("title.pack" to title, "s1/e02.pack" to episode)
    private val expected = setOf("s1/e02.pack")
    private val header = mapOf(
        "title" to "demo", "season" to "s1", "episode" to 2, "name" to "sample",
        "date" to "29 Feb 2000", "logline" to "maker",
    )
    private val pack = mapOf("header" to header, "ops" to emptyList<Any>())
    private val clean = mapOf("images" to listOf(mapOf("label" to "maker")))

    @Test fun creditsOutsideTheImageListCannotEscapeTheScan() {
        val fields = listOf(
            "maker", "source", "date", "licence", "tool", "model", "input_sha256", "output_sha256", "lock_sha256",
        )
        for (key in fields) {
            val visited = mutableListOf<String>()
            val errors = AssetsLedger.scanPackFields(files, expected) { name, bytes ->
                visited.add(name)
                check(bytes === files.getValue(name))
                if (bytes === title) clean else pack + (
                    "direction" to mapOf("extra" to listOf(mapOf(key to "private value")))
                )
            }
            check(visited == files.keys.toList())
            check(errors == listOf(Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, "Private asset field in episode pack")))
        }
    }

    @Test fun titleAndFailedEpisodeAreBothReportedWithoutPrivateValues() {
        val errors = AssetsLedger.scanPackFields(files, expected) { _, bytes ->
            if (bytes === title) mapOf("maker" to "private value") else null
        }
        check(errors.map { it.message } == listOf("Private asset field in title.pack", "Cannot verify episode pack"))
        check(errors.all { it.code == ProblemCode.PACK_PRIVATE_TEXT && it.severity == Severity.ERROR })
    }

    @Test fun cleanValuesAreAllowedButMissingTitleAndEmptyRootsFail() {
        check(AssetsLedger.scanPackFields(files, expected) { _, bytes -> if (bytes === title) clean else pack }.isEmpty())
        check(AssetsLedger.scanPackFields(files - "title.pack", expected) { _, _ -> pack }.isNotEmpty())
        check(AssetsLedger.scanPackFields(files, expected) { _, _ -> emptyMap<String, Any>() }.size == 2)
    }

    @Test fun onlyCanonicalDatesOnTheBoundEpisodeAreExempt() {
        val invalid = listOf(
            header - "date", header + ("date" to "2000-02-29"), header + ("date" to "29 Feb 1900"),
            header + ("date" to 1), header + ("episode" to 3), header + ("extra" to "value"),
            header + ("assetRefs" to listOf(mapOf("date" to "29 Feb 2000"))),
        )
        for (bad in invalid) {
            val errors = AssetsLedger.scanPackFields(files, expected) { _, bytes ->
                if (bytes === title) clean else pack + ("header" to bad)
            }
            check(errors.single().code == ProblemCode.PACK_PRIVATE_TEXT)
        }
    }

    @Test fun incompleteRosterAndFailedDecodesCannotPass() {
        check(AssetsLedger.scanPackFields(files, expected + "s1/e03.pack") { _, _ -> pack }.isNotEmpty())
        val errors = AssetsLedger.scanPackFields(files, expected) { _, _ -> error("private detail") }
        check(errors.size == 2 && errors.none { "private detail" in it.message })
    }
}

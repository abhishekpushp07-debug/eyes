package studio.script.compiler.report

import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

class PackFieldsTest {
    private val title = byteArrayOf(1)
    private val episode = byteArrayOf(2)
    private val files = mapOf("title.pack" to title, "e2.pack" to episode)
    private val clean = mapOf("images" to listOf(mapOf("label" to "maker")))

    @Test fun creditsOutsideTheImageListCannotEscapeTheScan() {
        val fields = listOf(
            "maker", "source", "date", "licence", "tool", "model", "input_sha256", "output_sha256", "lock_sha256",
        )
        for (key in fields) {
            val visited = mutableListOf<String>()
            val errors = AssetsLedger.scanPackFields(files) { name, bytes ->
                visited.add(name)
                check(bytes === files.getValue(name))
                if (bytes === title) clean else clean + ("extra" to listOf(mapOf(key to "private value")))
            }
            check(visited == files.keys.toList())
            check(errors == listOf(Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, "Private asset field in e2.pack")))
        }
    }

    @Test fun titleAndFailedEpisodeAreBothReportedWithoutPrivateValues() {
        val errors = AssetsLedger.scanPackFields(files) { _, bytes ->
            if (bytes === title) mapOf("maker" to "private value") else null
        }
        check(errors.map { it.message } == listOf("Private asset field in title.pack", "Cannot verify e2.pack"))
        check(errors.all { it.code == ProblemCode.PACK_PRIVATE_TEXT && it.severity == Severity.ERROR })
    }

    @Test fun cleanValuesAreAllowedButMissingTitleAndEmptyRootsFail() {
        check(AssetsLedger.scanPackFields(files) { _, _ -> clean }.isEmpty())
        check(AssetsLedger.scanPackFields(files - "title.pack") { _, _ -> clean }.isNotEmpty())
        check(AssetsLedger.scanPackFields(files) { _, _ -> emptyMap<String, Any>() }.size == 2)
    }
}

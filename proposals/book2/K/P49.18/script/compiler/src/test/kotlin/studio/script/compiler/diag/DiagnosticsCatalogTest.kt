package studio.script.compiler.diag

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.script.cli.WatchDraft

class DiagnosticsCatalogTest {
    private val root = File(System.getProperty("studio.pockets"))

    @Test fun matchesCompilerLiteralsInBothDirections() {
        val literal = Regex("\"([A-Z][A-Z0-9_]+_[A-Z0-9]+)\"")
        val codes = sortedSetOf<String>()
        for (id in listOf("P48.07", "P48.10", "P48.14", "P48.20")) {
            val source = root.resolve("$id/script/compiler/src/main")
            check(source.isDirectory)
            for (file in source.walkTopDown().filter { it.extension == "kt" }) {
                literal.findAll(file.readText()).forEach { codes += it.groupValues[1] }
            }
        }
        assertEquals(codes, Catalog.entries.keys)
    }

    @Test fun everyEntryPrintsItsAdviceUnderTheWatchCaret() {
        for ((code, entry) in Catalog.entries) {
            assertTrue(entry.problem.isNotBlank() && entry.action.isNotBlank())
            val advice = "${entry.owner} — ${entry.action}"
            val diagnostic = WatchDraft.Diagnostic("demo", 2, 2, "\tx", "$code ${entry.problem}", advice)
            assertTrue(diagnostic.render().endsWith("\n\t^\n$advice"))
        }
    }

    @Test fun generatedReferenceMatchesExactly() {
        val reference = root.resolve("P49.18/docs/diagnostics.md").readText()
        assertEquals(Catalog.markdown(), reference)
        assertEquals(Catalog.entries.size, reference.lineSequence().count { it.startsWith("| ") } - 2)
    }
}

fun main() = print(Catalog.markdown())

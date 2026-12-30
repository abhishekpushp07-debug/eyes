package studio.script.compiler.check

import studio.kernel.Hash
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.read.TitleSource
import java.nio.file.Files

/**
 * What was found in chapters that were out before a release waited for anything in them. Nobody but their writer may touch
 * them, so a release prints such a finding and goes on. Only that finding goes free, at its line, in that chapter to the letter.
 */
internal class KnownFindings(
    private val source: TitleSource,
    private val known: Set<String> = rows,
) {
    private val sums = mutableMapOf<String, String>()

    operator fun contains(problem: Problem): Boolean {
        val ref = problem.ref ?: return false
        return "${sums.getOrPut(ref.file) { sum(ref.file) }}\t${problem.code}\t${ref.line}" in known
    }

    /** What a release makes of a finding it waits for. */
    fun held(problem: Problem): Problem =
        if (problem in this) {
            problem.copy(severity = Severity.WARNING, message = "$KNOWN ${problem.message}")
        } else {
            problem.copy(severity = Severity.ERROR)
        }

    /** Empty for a file that is no chapter. */
    private fun sum(file: String): String {
        val path = source.titleDir.resolve(file)
        return if (path in source.scripts) Hash.sha256(Files.readAllBytes(path)).hex else ""
    }

    companion object {
        private const val FILE = "/known-findings.tsv"
        const val KNOWN = "Known before the rule, so no release waits here."

        val rows: Set<String> by lazy {
            val list = checkNotNull(KnownFindings::class.java.getResourceAsStream(FILE)) { "The list is missing" }
            list.bufferedReader().useLines { lines -> lines.filterNot { it.startsWith("#") }.toSet() }
        }
    }
}

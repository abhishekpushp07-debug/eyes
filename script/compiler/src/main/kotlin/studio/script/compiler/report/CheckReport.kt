package studio.script.compiler.report

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.check.ClueLedger
import studio.script.compiler.check.Guards
import studio.script.compiler.check.RuleResult
import studio.script.compiler.check.StructureChecks
import studio.script.compiler.check.TitleRules
import studio.script.compiler.check.authorScripts
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path

public data class CheckReport(
    val results: List<RuleResult>,
    val problems: List<Problem>,
) {
    public val failed: Int get() = results.count { !it.passed }

    /** Project only stable identifiers and verdicts. Labels and source material are machine-local. */
    public fun write(directory: Path) {
        Files.createDirectories(directory)
        val markdown =
            buildString {
                appendLine("# Story checks")
                appendLine()
                appendLine("| Rule | Episode | Result |")
                appendLine("|---|---:|---|")
                for (row in results) {
                    appendLine("| ${row.id} | ${row.episode ?: "Season"} | ${verdict(row)} |")
                }
            }
        val rows =
            results.map { row ->
                buildJsonObject {
                    put("rule", row.id)
                    put("episode", row.episode)
                    put("result", verdict(row))
                    put("severity", row.severity.name)
                }
            }
        Files.writeString(directory.resolve("checks.md"), markdown)
        Files.writeString(directory.resolve("checks.json"), JsonArray(rows).toString() + "\n")
    }

    private fun verdict(row: RuleResult) = if (row.passed) "PASS" else "FAIL"

    public companion object {
        public fun run(
            source: TitleSource,
            tree: SeasonTree,
            authorRules: Path? = null,
        ): CheckReport {
            val raw = authorScripts(source, tree)
            val rules = source.titleDir.resolve("rules.toml")
            val keywords = Stats.proofKeywords(rules)
            val requirements = TitleRules.read(rules)
            val rows =
                buildList {
                    addAll(StructureChecks.check(tree, keywords.getOrNull().orEmpty()))
                    requirements.getOrNull()?.let { addAll(it.check(tree, source.manifest, raw)) }
                    if (authorRules != null) {
                        addAll(ClueLedger.check(raw, authorRules.resolve("clues.toml")))
                        addAll(Guards.check(raw, authorRules.resolve("guards.toml")))
                    }
                }
            val errors =
                rows.filterNot { it.passed }.map {
                    val where = it.episode?.let { n -> " in episode $n" }.orEmpty()
                    Problem(ProblemCode.STORY_RULE_FAILED, it.severity, "Failed ${it.id}$where")
                }
            return CheckReport(rows, (keywords.problemsOrEmpty() + requirements.problemsOrEmpty()).distinct() + errors)
        }
    }
}

package studio.buildcheck

/** Two machine-checkable inventories for one beta invocation. Adapters must preserve duplicates. */
internal object BetaInventory {
    class Snapshot
    data class Suite(val module: String, val name: String)
    data class Source(val snapshot: Snapshot, val suite: Suite, val methods: List<String>)
    enum class Status { PASS, SKIP, FAILURE, ERROR }
    data class Case(val className: String, val method: String, val status: Status)
    data class Result(
        val snapshot: Snapshot, val suite: Suite, val tests: Int, val failures: Int, val errors: Int,
        val skipped: Int, val uncaught: Boolean, val cases: List<Case>, val malformed: Boolean = false
    )
    data class Rule(val snapshot: Snapshot, val id: String, val approvedSha256: String?)
    data class Placeholder(val id: String, val sha256: String)
    data class Scan(val snapshot: Snapshot, val placeholders: List<Placeholder>)
    data class Fact(val name: String, val problem: String?) {
        override fun toString() = "$name " + (problem?.let { "not met ($it)" } ?: "met")
    }

    // Independent of both the discovered sources and the test results.
    val required: List<Suite> = java.util.List.copyOf(listOf(
        Suite(":app", "studio.app.EverythingOnSeasonTest"),
        Suite(":app", "studio.app.LivedSeasonTest"),
        Suite(":sim", "studio.sim.BetaCampaignTest"),
        Suite(":app", "studio.app.InterruptedEverywhereTest"),
        Suite(":script:cli", "studio.script.cli.SpoilerScanIITest"),
        Suite(":app", "studio.app.audit.GoldenCensusTest"),
        Suite(":app", "studio.app.BetaA11yTest"),
        Suite(":app", "studio.app.SecondTitleIITest"),
        Suite(":app", "studio.app.PlaytestLogIITest"),
        Suite(":ui:hub", "studio.ui.hub.BetaFeedbackTest"),
        Suite(":app", "studio.app.NotInBuildTest")
    ))

    private val digest = Regex("[a-f0-9]{64}")
    private val identifier = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")

    class Report(facts: List<Fact>) {
        val facts: List<Fact> = java.util.List.copyOf(facts)
        val failed = this.facts.any { it.problem != null }
    }

    fun check(
        run: Snapshot, sources: List<Source>, results: List<Result>, rules: List<Rule>, scan: Scan?
    ): Report {
        val facts = mutableListOf<Fact>()
        val declarations = sources.groupBy { it.suite }
        val reports = results.groupBy { it.suite }
        for (suite in required) {
            val issue = checkSuite(run, declarations[suite].orEmpty(), reports[suite].orEmpty())
            facts.add(Fact("test ${suite.module} ${suite.name}", issue))
        }
        val extra = (declarations.keys + reports.keys) - required.toSet()
        if (extra.isNotEmpty()) facts.add(Fact("test selection", "unexpected suites=${extra.size}"))

        val policy = rules.groupBy { it.id }
        val actual = scan?.placeholders.orEmpty().groupBy { it.id }
        val scanIssue = when {
            scan == null -> "missing scan"
            scan.snapshot !== run -> "different snapshot"
            else -> null
        }
        facts.add(Fact("placeholder inventory", scanIssue))
        for ((index, id) in (policy.keys + actual.keys).sorted().withIndex()) {
            if (identifier.matches(id)) {
                val issue = checkPlaceholder(run, policy[id].orEmpty(), actual[id].orEmpty())
                facts.add(Fact("placeholder $id", issue ?: scanIssue))
            } else {
                facts.add(Fact("placeholder #${index + 1}", "invalid id"))
            }
        }
        return Report(facts)
    }

    private fun checkSuite(run: Snapshot, sources: List<Source>, results: List<Result>): String? {
        val source = sources.singleOrNull() ?: return "sources=${sources.size}"
        val result = results.singleOrNull() ?: return "reports=${results.size}"
        if (source.snapshot !== run || result.snapshot !== run) return "different snapshot"
        if (result.malformed) return "invalid report"
        val methods = source.methods.toSet()
        val cases = result.cases
        val declared = "tests=${result.tests} failures=${result.failures} " +
            "errors=${result.errors} skipped=${result.skipped}"
        return when {
            methods.isEmpty() || methods.size != source.methods.size ||
                methods.any { it.isBlank() || it.endsWith("()") } ->
                "invalid source methods=${source.methods.size}"
            result.tests != cases.size || result.failures != 0 || result.errors != 0 || result.skipped != 0 ->
                "$declared cases=${cases.size}"
            result.uncaught -> "uncaught exception"
            cases.any { it.className != source.suite.name } -> "foreign case"
            cases.any { it.status != Status.PASS } -> "nonpassing cases=${cases.count { it.status != Status.PASS }}"
            cases.size != methods.size || cases.map { it.method.removeSuffix("()") }.toSet() != methods ->
                "case mismatch expected=${methods.size} observed=${cases.size}"
            else -> null
        }
    }

    private fun checkPlaceholder(run: Snapshot, rules: List<Rule>, found: List<Placeholder>): String? {
        val rule = rules.singleOrNull() ?: return "rules=${rules.size} observed=${found.size}"
        if (rule.snapshot !== run) return "different snapshot"
        val approved = rule.approvedSha256
        return when {
            approved != null && !digest.matches(approved) -> "invalid approval"
            found.isEmpty() -> null
            found.size != 1 -> "observed=${found.size}"
            approved == null -> "unapproved"
            found.single().sha256 != approved -> "unapproved version"
            else -> null
        }
    }
}

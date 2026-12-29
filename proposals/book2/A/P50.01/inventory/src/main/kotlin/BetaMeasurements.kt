package studio.buildcheck

import studio.buildcheck.BetaInventory.Fact
import studio.buildcheck.BetaInventory.Report
import studio.buildcheck.BetaInventory.Snapshot

/** Fixed automated facts for P50.01. Build adapters preserve duplicates and ordered pack content hashes. */
internal object BetaMeasurements {
    data class Packs(val snapshot: Snapshot, val hashes: List<String>)
    data class Binding(
        val snapshot: Snapshot, val episode: Int, val hash: String, val targets: Int, val bound: Int, val fallbacks: Int
    )
    data class Counts(val flagsSet: Int, val carried: Int, val promises: Int, val orphans: Int)
    data class Campaign(
        val snapshot: Snapshot, val pocket: String, val started: Int, val completed: Int,
        val faults: Int, val deadEnds: Int, val violations: Int, val elapsedNs: Long? = null,
        val betaHashes: List<String>? = null, val decisions: Counts? = null
    )
    data class Boundary(
        val snapshot: Snapshot, val task: String, val outcome: String, val findings: Int, val outboundRows: Int? = null
    )

    private val digest = Regex("[0-9a-f]{64}")
    private val seasons = mapOf("P35.16" to 24_000, "P40.17" to 6_000, "P42.20" to 2_000, "P50.04" to 24_000)
    private val tasks = listOf(
        "checkStoryPath", "checkPayBoundary", "checkNoPrices", "checkOutbound",
        "checkNoIdentifiers", "checkPermissions", "checkNoWakeLocks"
    )

    fun check(
        run: Snapshot, packs: Packs?, bindings: List<Binding>, campaigns: List<Campaign>, boundaries: List<Boundary>
    ): Report {
        val facts = mutableListOf<Fact>()
        val hashes = packs?.hashes.orEmpty()
        val invalid = when {
            packs == null -> "missing manifest"
            packs.snapshot !== run -> "different snapshot"
            hashes.size != 6 || hashes.distinct().size != 6 ->
                "hashes=${hashes.size} distinct=${hashes.distinct().size}"
            hashes.any { !digest.matches(it) } -> "invalid content hash"
            else -> null
        }
        facts.add(Fact("beta packs", invalid))
        val episodes = bindings.groupBy { it.episode }
        for (episode in 1..6) {
            val rows = episodes[episode].orEmpty()
            val row = rows.singleOrNull()
            val problem = when {
                row == null -> "reports=${rows.size}"
                row.snapshot !== run -> "different snapshot"
                invalid != null -> invalid
                row.hash != hashes[episode - 1] -> "pack mismatch"
                row.targets <= 0 || row.bound != row.targets || row.fallbacks != 0 ->
                    "bound=${row.bound}/${row.targets} fallbacks=${row.fallbacks}"
                else -> null
            }
            facts.add(Fact("binding $episode", problem))
        }
        facts.addAll(campaignFacts(run, campaigns, hashes, invalid))
        facts.addAll(boundaryFacts(run, boundaries))
        val extra = bindings.count { it.episode !in 1..6 } +
            campaigns.count { it.pocket !in seasons } + boundaries.count { it.task !in tasks }
        if (extra > 0) facts.add(Fact("measurement selection", "unexpected reports=$extra"))
        return Report(facts)
    }

    private fun campaignFacts(run: Snapshot, campaigns: List<Campaign>, hashes: List<String>, invalid: String?
    ): List<Fact> = buildList {
        val grouped = campaigns.groupBy { it.pocket }
        for ((pocket, expected) in seasons) {
            val rows = grouped[pocket].orEmpty()
            val row = rows.singleOrNull()?.takeIf { it.snapshot === run }
            val missing = if (rows.size == 1) "different snapshot" else "reports=${rows.size}"
            val problem = when {
                row == null -> missing
                row.started != expected || row.completed != expected ->
                    "started=${row.started} completed=${row.completed} expected=$expected"
                row.faults != 0 || row.deadEnds != 0 || row.violations != 0 ->
                    "faults=${row.faults} deadEnds=${row.deadEnds} violations=${row.violations}"
                else -> null
            }
            add(Fact("campaign $pocket", problem))
            if (pocket == "P35.16" || pocket == "P50.04") {
                val elapsed = row?.elapsedNs
                val time = when {
                    row == null -> missing
                    elapsed == null -> "missing duration"
                    elapsed !in 1L until 120_000_000_000L -> "elapsedNs=$elapsed"
                    else -> null
                }
                add(Fact("budget $pocket", time))
            }
            if (pocket == "P50.04") {
                val mismatch = when {
                    row == null -> missing
                    invalid != null -> invalid
                    row.betaHashes != hashes -> "pack mismatch"
                    else -> null
                }
                add(Fact("campaign packs", mismatch))
                val counts = row?.decisions
                val issue = if (counts == Counts(69, 18, 31, 0)) null else counts?.toString() ?: "missing counts"
                add(Fact("campaign decisions", issue))
            }
        }
    }

    private fun boundaryFacts(run: Snapshot, boundaries: List<Boundary>): List<Fact> {
        val grouped = boundaries.groupBy { it.task }
        return tasks.map { task ->
            val rows = grouped[task].orEmpty()
            val row = rows.singleOrNull()
            val problem = when {
                row == null -> "reports=${rows.size}"
                row.snapshot !== run -> "different snapshot"
                row.outcome != "FRESH" -> "no fresh success"
                row.findings != 0 -> "findings=${row.findings}"
                task == "checkOutbound" && row.outboundRows != 8 -> "rows=${row.outboundRows}"
                else -> null
            }
            Fact("boundary $task", problem)
        }
    }
}

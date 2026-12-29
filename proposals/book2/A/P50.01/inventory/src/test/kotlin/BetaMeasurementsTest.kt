package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.buildcheck.BetaInventory.Report
import studio.buildcheck.BetaInventory.Snapshot
import studio.buildcheck.BetaMeasurements.Binding
import studio.buildcheck.BetaMeasurements.Boundary
import studio.buildcheck.BetaMeasurements.Campaign
import studio.buildcheck.BetaMeasurements.Counts
import studio.buildcheck.BetaMeasurements.Packs

class BetaMeasurementsTest {
    private val run = Snapshot()
    private val hashes = (1..6).map { it.toString().repeat(64) }
    private val packs = Packs(run, hashes)
    private val episodes = hashes.mapIndexed { index, hash -> Binding(run, index + 1, hash, 3, 3, 0) }
    private val ledger = Counts(69, 18, 31, 0)
    private val beta = Campaign(run, "P50.04", 24_000, 24_000, 0, 0, 0, 119_999_999_999, hashes, ledger)
    private val campaigns = listOf(
        Campaign(run, "P35.16", 24_000, 24_000, 0, 0, 0, 1),
        Campaign(run, "P40.17", 6_000, 6_000, 0, 0, 0),
        Campaign(run, "P42.20", 2_000, 2_000, 0, 0, 0),
        beta
    )
    private val tasks = listOf(
        "checkStoryPath", "checkPayBoundary", "checkNoPrices", "checkOutbound",
        "checkNoIdentifiers", "checkPermissions", "checkNoWakeLocks"
    ).map { Boundary(run, it, "FRESH", 0, if (it == "checkOutbound") 8 else null) }

    private fun check(
        plan: Packs? = packs, bindings: List<Binding> = episodes, summaries: List<Campaign> = campaigns,
        scans: List<Boundary> = tasks
    ) = BetaMeasurements.check(run, plan, bindings, summaries, scans)

    private fun reject(report: Report, name: String, message: String) {
        assertTrue(report.failed)
        val fact = report.facts.single { it.name == name }
        assertTrue(fact.toString(), fact.toString().startsWith("$name not met ("))
        assertTrue(fact.toString(), fact.problem.orEmpty().contains(message))
    }

    @Test fun fixedRosterHasOneLinePerFactInInputIndependentOrder() {
        val report = check()
        assertFalse(report.failed)
        assertEquals(22, report.facts.map { it.name }.distinct().size)
        assertEquals(22, report.facts.size)
        assertTrue(report.facts.all { it.toString().endsWith(" met") })
        assertEquals(report.facts, check(packs, episodes.reversed(), campaigns.reversed(), tasks.reversed()).facts)
    }

    @Test fun emptyEvidenceFailsEveryLine() {
        val report = check(null, emptyList(), emptyList(), emptyList())
        assertEquals(check().facts.map { it.name }, report.facts.map { it.name })
        assertTrue(report.facts.all { it.problem != null })
    }

    @Test fun absentStaleShortReusedAndMalformedPackSetsAreRejected() {
        reject(check(null), "beta packs", "missing")
        reject(check(packs.copy(snapshot = Snapshot())), "beta packs", "snapshot")
        for (values in listOf(hashes.drop(1), hashes + hashes[0], hashes.drop(1) + hashes[1])) {
            reject(check(Packs(run, values)), "beta packs", "hashes=")
        }
        for (bad in listOf("", "0".repeat(63), "g".repeat(64), "a".repeat(63) + "\n")) {
            val report = check(Packs(run, hashes.drop(1) + bad))
            reject(report, "beta packs", "invalid content hash")
            reject(report, "campaign packs", "invalid content hash")
        }
    }

    @Test fun eachBindingIsRequiredExactlyOnceInTheCurrentBuild() {
        for (row in episodes) {
            val fact = "binding ${row.episode}"
            reject(check(bindings = episodes - row), fact, "reports=0")
            reject(check(bindings = episodes + row), fact, "reports=2")
            reject(check(bindings = episodes - row + row.copy(snapshot = Snapshot())), fact, "snapshot")
        }
    }

    @Test fun rejectVacuousPartialOvercountAndNonzeroFallbacks() {
        val row = episodes.first()
        for (bad in listOf(
            row.copy(targets = 0, bound = 0), row.copy(targets = -1, bound = -1),
            row.copy(bound = 2), row.copy(bound = 4), row.copy(fallbacks = -1), row.copy(fallbacks = 1)
        )) reject(check(bindings = episodes - row + bad), "binding 1", "bound=${bad.bound}/${bad.targets}")
    }

    @Test fun neitherBindingsNorCampaignMayRedefineTheBuildPackOrder() {
        val row = episodes.first()
        reject(check(bindings = episodes - row + row.copy(hash = hashes[1])), "binding 1", "pack mismatch")
        for (wrong in listOf(null, hashes.reversed(), hashes.dropLast(1), hashes + hashes[0])) {
            reject(check(summaries = campaigns - beta + beta.copy(betaHashes = wrong)), "campaign packs", "mismatch")
        }
        val changed = check(packs.copy(hashes = hashes.reversed()))
        reject(changed, "campaign packs", "mismatch")
        reject(changed, "binding 6", "mismatch")
    }

    @Test fun everyCampaignIsRequiredExactlyOnceWithBothExactCounts() {
        for (row in campaigns) {
            val name = "campaign ${row.pocket}"
            val remaining = campaigns - row
            reject(check(summaries = remaining), name, "reports=0")
            reject(check(summaries = campaigns + row), name, "reports=2")
            reject(check(summaries = remaining + row.copy(snapshot = Snapshot())), name, "snapshot")
            for (delta in listOf(-1, 1)) {
                val bad = row.completed + delta
                reject(check(summaries = remaining + row.copy(started = bad)), name, "started=$bad")
                reject(check(summaries = remaining + row.copy(completed = bad)), name, "completed=$bad")
            }
        }
    }

    @Test fun countsCannotCancelFaultsDeadEndsOrRuleFailures() {
        for (row in campaigns) {
            for (bad in listOf(row.copy(faults = 1), row.copy(deadEnds = -1), row.copy(violations = 1))) {
                reject(check(summaries = campaigns - row + bad), "campaign ${row.pocket}", "faults=")
            }
        }
    }

    @Test fun bothAutomatedBudgetsAreStrictAndCannotBeDeferred() {
        for (row in listOf(campaigns.first(), beta)) {
            for (ns in listOf(null, Long.MIN_VALUE, 0L, 120_000_000_000L, Long.MAX_VALUE)) {
                val report = check(summaries = campaigns - row + row.copy(elapsedNs = ns))
                reject(report, "budget ${row.pocket}", if (ns == null) "missing" else "elapsedNs=$ns")
            }
        }
    }

    @Test fun allFourDecisionCountsKeepTheirMeanings() {
        for (bad in listOf(
            null, ledger.copy(flagsSet = 68), ledger.copy(carried = 19),
            ledger.copy(promises = 30), ledger.copy(orphans = 1), Counts(69, 31, 18, 0)
        )) {
            val report = check(summaries = campaigns - beta + beta.copy(decisions = bad))
            reject(report, "campaign decisions", bad?.toString() ?: "missing")
        }
    }

    @Test fun everyBoundaryHasOneFreshCleanReport() {
        for (row in tasks) {
            val name = "boundary ${row.task}"
            val remaining = tasks - row
            reject(check(scans = remaining), name, "reports=0")
            reject(check(scans = tasks + row), name, "reports=2")
            reject(check(scans = remaining + row.copy(snapshot = Snapshot())), name, "snapshot")
            for (count in listOf(-1, 1)) reject(check(scans = remaining + row.copy(findings = count)), name, "=$count")
            for (state in listOf("FAILED", "FILTERED", "FROM_CACHE", "UP_TO_DATE", "SKIPPED", "pending-live", "")) {
                reject(check(scans = remaining + row.copy(outcome = state)), name, "fresh")
            }
        }
    }

    @Test fun outboundMustCheckEightRows() {
        val outbound = tasks.single { it.task == "checkOutbound" }
        for (n in listOf(null, 7, 9)) {
            val report = check(scans = tasks - outbound + outbound.copy(outboundRows = n))
            reject(report, "boundary checkOutbound", "rows=$n")
        }
    }

    @Test fun unexpectedInputsNeverEchoUntrustedIds() {
        val label = "bad\nsentinel"
        val report = check(
            bindings = episodes + episodes.first().copy(episode = 0),
            summaries = campaigns + beta.copy(pocket = label),
            scans = tasks + tasks.first().copy(task = label, outcome = label)
        )
        reject(report, "measurement selection", "unexpected reports=3")
        assertTrue(report.facts.none { '\n' in it.toString() || "sentinel" in it.toString() })
    }
}

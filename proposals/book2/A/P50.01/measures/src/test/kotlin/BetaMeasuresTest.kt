package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.buildcheck.BetaInventory.Snapshot
import studio.buildcheck.BetaMeasures.Item
import studio.buildcheck.BetaMeasures.Observation
import studio.buildcheck.BetaMeasures.State

class BetaMeasuresTest {
    private val run = Snapshot()
    private fun reading(key: String, value: Long, findings: Int? = null) =
        Observation(run, key, State.FRESH, value, findings)

    private val observations = listOf(
        reading("P36.04.PREVIEW_BYTES", 32),
        reading("P38.24.WARM_FLOOR_NS", 80_000_000),
        reading("P38.24.WARM_REFERENCE_NS", 80_000_000),
        reading("P39.06.ARRIVALS_PER_TITLE_DAY", 1),
        reading("P39.06.NOTIFICATIONS_PER_DAY", 3),
        reading("P42.24.LANGUAGE_FLOOR_NS", 300_000_000),
        reading("P43.23.DELIVERY_SCREENSHOTS", 6),
        reading("P43.24.VERIFY_FLOOR_NS", 600_000_000),
        reading("P46.06.QUEUE_BATCHES", 200),
        reading("P46.06.QUEUE_AGE_MS", 604_800_000),
        reading("P46.09.RAW_RETENTION_MS", 2_592_000_000),
        reading("P47.18.REST_FRAMES", 0),
        reading("P47.18.REST_RECOMPOSITIONS", 0),
        reading("P48.04.DECODERS", 1),
        reading("P48.20.OPENING_FILM_MS", 120_000),
        reading("P48.24.FIRST_FRAME_FLOOR_NS", 600_000_000),
        reading("P48.24.FIRST_FRAME_REFERENCE_NS", 300_000_000),
        reading("P48.24.SEEK_FLOOR_NS", 300_000_000),
        reading("P48.24.SEEK_REFERENCE_NS", 150_000_000),
        reading("P49.02.INCREMENTAL_NS", 299_999_999),
        reading("P49.24.CLEAN_NS", 2_999_999_999),
        reading("P50.06.RELEASE_OUTPUTS", 7, 0),
        reading("P50.07.SPOILER_INPUTS", 94, 0),
        reading("P50.08.GOLDEN_SCREENS", 75, 0),
        reading("P50.09.ACCESSIBLE_SEASONS", 4, 0),
        reading("P50.20.SEAMS", 23, 0),
        reading("P50.21.LEDGER_ROWS", 1_250)
    )

    private fun changed(vararg replacements: Observation) =
        BetaMeasures.check(run, observations.filter { row -> replacements.none { it.key == row.key } } + replacements)

    private fun rejected(row: Observation) {
        val report = changed(row)
        assertTrue(row.key, report.failed)
        assertEquals(0, report.pending)
        assertTrue(report.lines.single { "not met" in it }.startsWith("${row.key} not met ("))
    }

    @Test fun fixedOrderAndInclusiveAndStrictLimits() {
        val rows = observations.reversed().toMutableList()
        val result = BetaMeasures.check(run, rows)
        rows.clear()
        assertEquals(observations.map { "${it.key} met" }, result.lines)
        assertEquals(0, result.pending)
        assertFalse(result.failed)
    }

    @Test fun eachMissingOrDuplicatedFactFailsIndividually() {
        for (item in observations) {
            for (count in listOf(0, 2)) {
                val rows = observations - item + List(count) { item }
                val result = BetaMeasures.check(run, rows)
                assertTrue(result.failed)
                assertEquals("${item.key} not met (reports=$count)", result.lines.single { "not met" in it })
            }
        }
    }

    @Test fun snapshotsAndStatesCannotOverrideMissingProof() {
        for (row in observations) {
            rejected(row.copy(snapshot = Snapshot()))
            rejected(row.copy(state = State.INVALID))
            rejected(row.copy(value = null))
            rejected(row.copy(value = Long.MIN_VALUE))
        }
    }

    @Test fun oneUnitOverBudgetFailsWithMeasurement() {
        for (row in observations.take(21)) {
            val over = row.value!! + 1
            val result = changed(row.copy(value = over))
            assertTrue(result.failed)
            assertTrue(result.lines.single { "not met" in it }.contains("value=$over "))
        }
    }

    @Test fun zeroTimeIsMissingButIdleZeroIsValid() {
        for (row in observations.filter { it.key.endsWith("_NS") }) rejected(row.copy(value = 0))
        rejected(observations.first().copy(value = 0))
        assertFalse(changed(reading(Item.REST_FRAMES.key, 0)).failed)
    }

    @Test fun pendingIsExplicitAndSeparateFromMeasuredSuccess() {
        val pending = listOf(
            Observation(run, Item.WARM_FLOOR_NS.key, State.PENDING_DEVICE),
            Observation(run, Item.DELIVERY_SCREENSHOTS.key, State.PENDING_LIVE)
        )
        val report = changed(*pending.toTypedArray())
        assertFalse(report.failed)
        assertEquals(2, report.pending)
        assertEquals(
            listOf("P38.24.WARM_FLOOR_NS pending-device", "P43.23.DELIVERY_SCREENSHOTS pending-live"),
            report.lines.filter { "pending-" in it }
        )
        for (row in pending) {
            rejected(row.copy(snapshot = Snapshot()))
            rejected(row.copy(value = 0L))
            rejected(row.copy(findings = 1))
            assertTrue(changed(row, row).failed)
        }
    }

    @Test fun pendingCannotExcuseBadMeasurementsOrSuppressOtherFailures() {
        val key = Item.SEEK_REFERENCE_NS.key
        val over = reading(key, 150_000_001)
        val pending = Observation(run, key, State.PENDING_DEVICE)
        rejected(over.copy(state = pending.state))
        assertTrue(changed(over, pending).failed)
        val report = changed(pending, reading(Item.REST_FRAMES.key, 2))
        assertTrue(report.failed)
        assertEquals(1, report.pending)
    }

    @Test fun deferralRequiresTheExactKind() {
        for (row in observations) {
            val device = row.key.startsWith("P38.") || row.key.startsWith("P42.") ||
                row.key.startsWith("P43.24") || row.key.startsWith("P48.24")
            val live = row.key.startsWith("P43.23")
            assertEquals(!device, changed(Observation(run, row.key, State.PENDING_DEVICE)).failed)
            assertEquals(!live, changed(Observation(run, row.key, State.PENDING_LIVE)).failed)
        }
    }

    @Test fun eachAuditNeedsPositiveCoverageAndZeroVerifiedFindings() {
        for (row in observations.filter { it.findings != null }) {
            rejected(row.copy(value = 0))
            for (findings in listOf(null, -1, 1)) rejected(row.copy(findings = findings))
        }
        rejected(reading(Item.ACCESSIBLE_SEASONS.key, 3, 0))
        rejected(reading(Item.ACCESSIBLE_SEASONS.key, 5, 0))
        rejected(observations.first().copy(findings = 0))
    }

    @Test fun ledgerAndDeliveryCountsAreExact() {
        for (value in listOf(1_249L, 1_251L, Long.MAX_VALUE)) rejected(reading(Item.LEDGER_ROWS.key, value))
        for (value in listOf(0L, 5L, 7L)) rejected(reading(Item.DELIVERY_SCREENSHOTS.key, value))
    }

    @Test fun unsolicitedKeysCannotInjectLinesOrLeakText() {
        val extra = reading("untrusted\r\nnew fact met", 0)
        val report = BetaMeasures.check(run, observations + extra + extra)
        assertTrue(report.failed)
        assertEquals(28, report.lines.size)
        assertEquals("measure selection not met (unexpected reports=2)", report.lines.last())
        assertTrue(report.lines.none { '\n' in it || '\r' in it || "untrusted" in it })
    }
}

package studio.buildcheck

import studio.buildcheck.BetaInventory.Fact
import studio.buildcheck.BetaInventory.Snapshot
import studio.buildcheck.BetaMeasures.Kind.AUDIT
import studio.buildcheck.BetaMeasures.Kind.BUDGET
import studio.buildcheck.BetaMeasures.Kind.DEVICE
import studio.buildcheck.BetaMeasures.Kind.LIVE

/** Fixed subset of the P50.01 inventory. Never derive required keys or limits from the observations. */
internal object BetaMeasures {
    enum class Kind { BUDGET, DEVICE, AUDIT, LIVE, COUNT }
    enum class State { FRESH, PENDING_DEVICE, PENDING_LIVE, INVALID }

    enum class Item(val pocket: String, val kind: Kind, val range: LongRange) {
        PREVIEW_BYTES("P36.04", BUDGET, 1L..32L),
        WARM_FLOOR_NS("P38.24", DEVICE, 1L..80_000_000L),
        WARM_REFERENCE_NS("P38.24", DEVICE, 1L..80_000_000L),
        ARRIVALS_PER_TITLE_DAY("P39.06", BUDGET, 0L..1L),
        NOTIFICATIONS_PER_DAY("P39.06", BUDGET, 0L..3L),
        LANGUAGE_FLOOR_NS("P42.24", DEVICE, 1L..300_000_000L),
        DELIVERY_SCREENSHOTS("P43.23", LIVE, 6L..6L),
        VERIFY_FLOOR_NS("P43.24", DEVICE, 1L..600_000_000L),
        QUEUE_BATCHES("P46.06", BUDGET, 0L..200L),
        QUEUE_AGE_MS("P46.06", BUDGET, 0L..604_800_000L),
        RAW_RETENTION_MS("P46.09", BUDGET, 0L..2_592_000_000L),
        REST_FRAMES("P47.18", BUDGET, 0L..0L),
        REST_RECOMPOSITIONS("P47.18", BUDGET, 0L..0L),
        DECODERS("P48.04", BUDGET, 0L..1L),
        OPENING_FILM_MS("P48.20", BUDGET, 0L..120_000L),
        FIRST_FRAME_FLOOR_NS("P48.24", DEVICE, 1L..600_000_000L),
        FIRST_FRAME_REFERENCE_NS("P48.24", DEVICE, 1L..300_000_000L),
        SEEK_FLOOR_NS("P48.24", DEVICE, 1L..300_000_000L),
        SEEK_REFERENCE_NS("P48.24", DEVICE, 1L..150_000_000L),
        INCREMENTAL_NS("P49.02", BUDGET, 1L until 300_000_000L),
        CLEAN_NS("P49.24", BUDGET, 1L until 3_000_000_000L),
        RELEASE_OUTPUTS("P50.06", AUDIT, 1L..Long.MAX_VALUE),
        SPOILER_INPUTS("P50.07", AUDIT, 1L..Long.MAX_VALUE),
        GOLDEN_SCREENS("P50.08", AUDIT, 1L..Long.MAX_VALUE),
        ACCESSIBLE_SEASONS("P50.09", AUDIT, 4L..4L),
        SEAMS("P50.20", AUDIT, 1L..Long.MAX_VALUE),
        LEDGER_ROWS("P50.21", Kind.COUNT, 1_250L..1_250L);

        val key = "$pocket.$name"
    }

    data class Observation(
        val snapshot: Snapshot, val key: String, val state: State, val value: Long? = null, val findings: Int? = null
    )

    class Report(lines: List<String>, val failed: Boolean, val pending: Int) {
        val lines: List<String> = java.util.List.copyOf(lines)
    }

    fun check(run: Snapshot, rows: List<Observation>): Report {
        val inputs = rows.groupBy { it.key }.toMutableMap()
        val lines = mutableListOf<String>()
        var failed = false
        var pending = 0
        for (item in Item.entries) {
            val matches = inputs.remove(item.key).orEmpty()
            val row = matches.singleOrNull()
            val problem = when {
                row == null -> "reports=${matches.size}"
                row.snapshot !== run -> "different snapshot"
                row.state == State.FRESH -> measured(item, row)
                row.value != null || row.findings != null -> "unverified value=${row.value} findings=${row.findings}"
                row.state == State.PENDING_DEVICE && item.kind == DEVICE -> {
                    lines.add("${item.key} pending-device")
                    pending++
                    continue
                }
                row.state == State.PENDING_LIVE && item.kind == LIVE -> {
                    lines.add("${item.key} pending-live")
                    pending++
                    continue
                }
                else -> "ineligible state=${row.state}"
            }
            lines.add(Fact(item.key, problem).toString())
            if (problem != null) failed = true
        }
        if (inputs.isNotEmpty()) {
            val extra = inputs.values.sumOf { it.size }
            lines.add(Fact("measure selection", "unexpected reports=$extra").toString())
            failed = true
        }
        return Report(lines, failed, pending)
    }

    private fun measured(item: Item, row: Observation): String? {
        val value = row.value ?: return "missing value"
        if (item.kind == AUDIT && row.findings != 0) return "checked=$value findings=${row.findings}"
        if (item.kind != AUDIT && row.findings != null) return "unexpected findings=${row.findings}"
        if (value !in item.range) return "value=$value expected=${item.range}"
        return null
    }
}

package studio.verification

import java.math.BigDecimal
import java.math.RoundingMode

internal enum class Graphics { STANDARD, LIGHTER }

internal data class BatterySample(
    val mode: Graphics,
    val phone: String,
    val runId: String,
    val brightness: Int,
    val unpluggedThroughout: Boolean,
    val saverOffThroughout: Boolean,
    val fixedBrightnessThroughout: Boolean,
    val completedPasses: Int,
    val appDrainMicroAh: Long,
    val screenMillis: Long,
)

internal fun batteryReport(standard: BatterySample, lighter: BatterySample): List<Pair<BatterySample, BigDecimal>> {
    require(standard.mode == Graphics.STANDARD && lighter.mode == Graphics.LIGHTER)
    require(standard.phone == lighter.phone && standard.brightness == lighter.brightness)
    require(standard.runId != lighter.runId)
    return listOf(standard, lighter).map { sample ->
        require(sample.phone.isNotBlank() && sample.runId.isNotBlank() && sample.brightness >= 0)
        require(sample.unpluggedThroughout && sample.fixedBrightnessThroughout && sample.saverOffThroughout)
        require(sample.completedPasses == 2 && sample.appDrainMicroAh >= 0 && sample.screenMillis > 0)
        // 1,800,000 ms per half hour divided by 1,000 microamp-hours per mAh. Round only for display.
        val drain = sample.appDrainMicroAh.toBigDecimal() * BigDecimal(1800)
        sample to drain.divide(sample.screenMillis.toBigDecimal(), 6, RoundingMode.HALF_UP)
    }
}

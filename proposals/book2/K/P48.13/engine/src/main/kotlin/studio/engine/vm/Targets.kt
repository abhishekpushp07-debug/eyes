@file:JvmName("TimeTargetPredicates")

package studio.engine.vm

import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.math.abs

// Check both frames first. Their nonnegative difference in either direction fits in Int.
private fun near(expected: Int, actual: Int, within: Int, frameCount: Int): Boolean =
    expected in 0 until frameCount && actual in 0 until frameCount && abs(expected - actual) <= within

internal fun Moment.accepts(submitted: Target, within: Int, frameCount: Int): Boolean =
    submitted is Moment && clip == submitted.clip && near(frame, submitted.frame, within, frameCount)

internal fun Stretch.accepts(submitted: Target, within: Int, frameCount: Int): Boolean =
    submitted is Stretch && clip == submitted.clip && from <= to && submitted.from <= submitted.to &&
        near(from, submitted.from, within, frameCount) && near(to, submitted.to, within, frameCount)

// The binding names the whole visible span. There is no privileged frame inside it.
internal fun acceptsRegionAt(
    clip: AssetId,
    region: RegionId,
    span: IntRange,
    submitted: Target,
    frameCount: Int,
): Boolean =
    submitted is RegionAt && submitted.clip == clip && submitted.region == region && region.value.isNotBlank() &&
        span.first >= 0 && span.last < frameCount && submitted.frame in span

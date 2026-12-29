package studio.script.model.ir

import studio.kernel.AssetId

/** Provisional until the shared identifier and wire format are assigned. */
@JvmInline
public value class RegionId(public val value: String)

// Exact selection values. Only the declaring option supplies a tolerance or span.
public data class Moment(val clip: AssetId, val frame: Int) : Target

public data class Stretch(val clip: AssetId, val from: Int, val to: Int) : Target

public data class RegionAt(val clip: AssetId, val frame: Int, val region: RegionId) : Target

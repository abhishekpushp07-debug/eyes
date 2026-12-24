package studio.render.scene3d.filament

private const val GLES_3 = 0x30000

internal enum class Refusal { GLES, FLOOR, GOVERNOR, ENGINE }

/** The GLES version uses ActivityManager's unsigned 16.16 representation. */
internal data class Probe(
    val glesVersion: Int,
    val floor: Boolean,
    val titleAllowsFloor: Boolean,
    val allowed: Boolean,
) {
    fun refusal(): Refusal? =
        when {
            glesVersion < GLES_3 -> Refusal.GLES
            floor && !titleAllowsFloor -> Refusal.FLOOR
            !allowed -> Refusal.GOVERNOR
            else -> null
        }
}

package studio.render.scene3d.filament

import kotlin.math.cos
import kotlin.math.sin

internal data class LightDirection(
    val x: Double,
    val y: Double,
    val z: Double,
)

internal data class EnvironmentLight(
    val id: String,
    val intensityLux: Double,
    val rotation: Double,
)

internal data class DirectionalKey(
    val lux: Double,
    val kelvin: Double,
    val yaw: Double,
    val elevation: Double,
    val shadowRadius: Double,
)

internal class LightRig private constructor(
    val environment: EnvironmentLight,
    val key: DirectionalKey,
    val exposureEv: Double,
    val backgroundToken: String,
    val cameraRelative: Boolean,
) {
    /** Direction of the incoming light. Inputs and authored angles are degrees. */
    fun direction(
        yaw: Double,
        pitch: Double = LEVEL,
    ): LightDirection {
        val azimuth = Math.toRadians(key.yaw)
        val height = Math.toRadians(key.elevation)
        val right = -cos(height) * sin(azimuth)
        val up = -sin(height)
        val back = -cos(height) * cos(azimuth)
        if (!cameraRelative) return LightDirection(right, up, back)
        val tilt = Math.toRadians(pitch)
        val turn = Math.toRadians(yaw)
        val z = back * cos(tilt) - up * sin(tilt)
        return LightDirection(
            right * cos(turn) + z * sin(turn),
            up * cos(tilt) + back * sin(tilt),
            z * cos(turn) - right * sin(turn),
        )
    }

    companion object {
        private const val LEVEL = 0.0
        private const val OVERHEAD = 90.0
        private const val MIN_TEMP = 1000.0
        private const val MAX_TEMP = 40000.0
        private const val NO_LIGHT = 0.0
        private const val HARD_SHADOW = 0.0
        private val slug = Regex("[a-z][a-z0-9_-]{0,63}")

        fun parse(fields: Map<String, String>): LightRig? {
            val environment =
                EnvironmentLight(
                    fields["environment"]?.takeIf { slug.matches(it) } ?: return null,
                    fields.number("lux")?.takeIf { it >= NO_LIGHT } ?: return null,
                    fields.number("rotation") ?: return null,
                )
            return LightRig(
                environment,
                readKey(fields) ?: return null,
                fields.number("ev") ?: return null,
                fields["background"]?.takeIf { slug.matches(it) } ?: return null,
                (fields["relative"] ?: "true").toBooleanStrictOrNull() ?: return null,
            )
        }

        private fun readKey(fields: Map<String, String>): DirectionalKey? {
            return DirectionalKey(
                fields.number("keyLux")?.takeIf { it > NO_LIGHT } ?: return null,
                fields.number("kelvin")?.takeIf { it in MIN_TEMP..MAX_TEMP } ?: return null,
                fields.number("yaw") ?: return null,
                fields.number("elevation")?.takeIf { it in LEVEL..OVERHEAD } ?: return null,
                fields.number("shadow")?.takeIf { it >= HARD_SHADOW } ?: return null,
            )
        }

        private fun Map<String, String>.number(key: String): Double? =
            get(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

internal class LightRigs(
    private val additional: Map<String, LightRig>,
    private val warning: (String) -> Unit,
) {
    private val warned = mutableSetOf<String>()

    fun resolve(id: String): LightRig =
        additional[id] ?: defaults[id] ?: defaults.getValue("desk").also {
            if (warned.add(id)) warning(id)
        }

    private companion object {
        val defaults =
            listOf(
                mapOf(
                    "environment" to "desk",
                    "lux" to "9000",
                    "rotation" to "15",
                    "keyLux" to "24000",
                    "kelvin" to "3400",
                    "yaw" to "-48",
                    "elevation" to "42",
                    "shadow" to "0.08",
                    "ev" to "12",
                    "background" to "surface",
                ),
                mapOf(
                    "environment" to "office",
                    "lux" to "14000",
                    "rotation" to "0",
                    "keyLux" to "18000",
                    "kelvin" to "6400",
                    "yaw" to "10",
                    "elevation" to "78",
                    "shadow" to "0.16",
                    "ev" to "12",
                    "background" to "surface",
                ),
                mapOf(
                    "environment" to "night",
                    "lux" to "600",
                    "rotation" to "-30",
                    "keyLux" to "7000",
                    "kelvin" to "4600",
                    "yaw" to "58",
                    "elevation" to "24",
                    "shadow" to "0.012",
                    "ev" to "11",
                    "background" to "surface",
                ),
            ).map { checkNotNull(LightRig.parse(it)) }.associateBy { it.environment.id }
    }
}

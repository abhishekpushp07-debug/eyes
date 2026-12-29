package studio.services.core.config

import java.math.BigDecimal
import java.security.GeneralSecurityException
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.Collections

// P46.17 emits sorted, compact ASCII JSON. Accept only that layout and the inert schema's registries.
private val envelopeShape = Regex("""\{"payload":"([A-Za-z0-9+/=]+)","signature":"([A-Za-z0-9+/=]+)"}""")
private val payloadShape = Regex(
    """\{"minVersion":([1-9][0-9]{0,9}),(?:"notice":"(sample_maintenance)",)?""" +
        """"off":\{([^{}]*)},"release":\{([^{}]*)},"sampling":(-?[0-9](?:\.[0-9]+)?(?:e[+-]?[0-9]+)?)}"""
)

internal class ConfigVerify(
    private val pinnedKey: RSAPublicKey,
    buildFloor: Int,
    samplingCeiling: Float,
    unreleased: Map<EpisodeKey, Long> = emptyMap()
) {
    private val earliest = unreleased.toMap()
    val defaults = Config(buildFloor, emptyMap(), samplingCeiling, emptyMap(), null)

    init {
        require(pinnedKey.modulus.bitLength() >= 2048)
        require(buildFloor >= 1 && samplingCeiling in 0f..1f)
        require(earliest.values.all { it in 0L..253402300799999L })
    }

    fun read(envelope: String): Config? = parse(envelope, restoring = false)

    // Only an existing cache may predate stricter build limits. Always check the signature and schema.
    fun restore(envelope: String?): Config = envelope?.let { parse(it, restoring = true) } ?: defaults

    private fun parse(envelope: String, restoring: Boolean): Config? {
        if (envelope.length > 16_384) return null
        val fields = envelopeShape.matchEntire(envelope)?.destructured ?: return null
        val (body, signature) = fields
        try {
            val bytes = decode(body)
            if (bytes.size > 8192) return null
            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(pinnedKey)
            verifier.update(bytes)
            if (!verifier.verify(decode(signature))) return null
            val (version, notice, off, release, rate) =
                payloadShape.matchEntire(bytes.toString(Charsets.US_ASCII))?.destructured ?: return null
            val floor = version.toInt()
            val sampling = BigDecimal(rate)
            val ceiling = BigDecimal(defaults.sampling.toString())
            if (sampling.signum() < 0 || sampling > BigDecimal.ONE) return null
            if (!restoring && (floor < defaults.minVersion || sampling > ceiling)) return null
            return Config(
                maxOf(floor, defaults.minVersion), disables(off), sampling.min(ceiling).toFloat(),
                delays(release, restoring),
                if (notice.isEmpty()) null else NoticeKey.SampleMaintenance
            )
        } catch (_: GeneralSecurityException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
    }

    private fun decode(value: String): ByteArray =
        Base64.getDecoder().decode(value).also { require(Base64.getEncoder().encodeToString(it) == value) }

    private fun disables(raw: String): Map<Feature, DeviceRule> {
        if (raw.isEmpty()) return emptyMap()
        val rules = mutableMapOf<Feature, DeviceRule>()
        for (item in raw.split(',')) {
            val key = when (item.substringBefore(':')) {
                "\"scene3d\"" -> Feature.Scene3d
                "\"video\"" -> Feature.Video
                else -> throw IllegalArgumentException()
            }
            val rule = when (item.substringAfter(':')) {
                "\"*\"" -> DeviceRule.Everyone
                "[\"SampleModel\"]" -> DeviceRule.SampleModel
                else -> throw IllegalArgumentException()
            }
            require(rules.put(key, rule) == null)
        }
        return Collections.unmodifiableMap(rules)
    }

    private fun delays(raw: String, restoring: Boolean): Map<EpisodeKey, Long> {
        if (raw.isEmpty()) return emptyMap()
        val delays = mutableMapOf<EpisodeKey, Long>()
        for (item in raw.split(',')) {
            val field = item.substringBefore(':')
            val key = EpisodeKey(field.removeSurrounding("\""))
            val floor = requireNotNull(earliest[key])
            val date = item.substringAfter(':').toLong()
            require(item == "\"${key.value}\":$date" && date in 0L..253402300799999L)
            require(restoring || date >= floor)
            require(delays.put(key, maxOf(date, floor)) == null)
        }
        return Collections.unmodifiableMap(delays)
    }
}

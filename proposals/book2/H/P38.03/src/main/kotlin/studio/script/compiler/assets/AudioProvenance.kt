package studio.script.compiler.assets

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/** The manifest supplies the use and measurements independently of intake metadata. */
internal object AudioProvenance {
    enum class Use { VOICE, BED, TENSION, CUE }
    data class Asset(val id: String, val use: Use, val bytes: Long, val sha256: String)
    enum class Issue {
        AUDIO_SIDECAR_MISSING, AUDIO_SIDECAR_INVALID, AUDIO_CONSENT_MISSING,
        AUDIO_IMITATION_REFUSED, AUDIO_LICENCE_MISSING, ASSET_CHECKSUM_MISMATCH,
    }

    private val digest = Regex("[0-9a-f]{64}")
    private val reference = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val fields = setOf(
        "source", "performer", "input_sha256", "output_sha256", "seconds", "lufs", "peak",
        "consent", "tool", "model", "imitates", "licence",
    )

    fun forbiddenKey(keys: Sequence<String>) = keys.any { it in fields }

    fun check(asset: Asset, data: Map<String, String>?): Issue? {
        if (data == null) return Issue.AUDIO_SIDECAR_MISSING
        val source = data["source"]
        if (source !in setOf("recorded", "synthetic", "library", "generated") ||
            !fields.containsAll(data.keys) || data["performer"].isNullOrBlank() ||
            !digest.matches(data["input_sha256"].orEmpty()) || !digest.matches(data["output_sha256"].orEmpty()) ||
            asset.bytes <= 0 || !reference.matches(asset.id) || asset.id in fields ||
            listOf("seconds", "lufs", "peak").any { data[it]?.toDoubleOrNull()?.isFinite() != true } ||
            data.getValue("seconds").toDouble() <= 0
        ) return Issue.AUDIO_SIDECAR_INVALID
        if (data["output_sha256"] != asset.sha256) return Issue.ASSET_CHECKSUM_MISMATCH
        if (source == "library" && data["licence"].isNullOrBlank()) return Issue.AUDIO_LICENCE_MISSING
        if (asset.use == Use.VOICE) {
            if (source == "recorded" && !reference.matches(data["consent"].orEmpty())) {
                return Issue.AUDIO_CONSENT_MISSING
            }
            if (source == "synthetic") {
                if (data["imitates"] != "nobody") return Issue.AUDIO_IMITATION_REFUSED
                if (data["tool"].isNullOrBlank() || data["model"].isNullOrBlank()) return Issue.AUDIO_SIDECAR_INVALID
            }
        }
        return null
    }

    data class Declaration(
        val outputSha256: String,
        val consent: String? = null,
        val tool: String? = null,
        val model: String? = null,
        val imitates: String? = null,
    )

    /** Read only the flat string object emitted by intake. An operator cannot replace intake facts. */
    fun staged(stage: Path, asset: Asset, proof: Declaration?): Map<String, String>? {
        if (!Regex("[a-z][a-z0-9_-]{0,127}").matches(asset.id)) return emptyMap()
        val bundle = stage.resolve(asset.id)
        val file = bundle.resolve("sidecar.json")
        if (Files.isSymbolicLink(bundle) || Files.isSymbolicLink(file)) return emptyMap()
        val text = try {
            Files.newInputStream(file).use { input ->
                val bytes = input.readNBytes(65537)
                if (bytes.size > 65536 || bytes.any { it < 0 }) return emptyMap()
                bytes.toString(Charsets.US_ASCII)
            }
        } catch (_: NoSuchFileException) {
            return null
        } catch (_: java.io.IOException) {
            return emptyMap()
        }
        val data = parseIntake(text) ?: return emptyMap()
        if (proof != null) {
            if (asset.use != Use.VOICE || proof.outputSha256 != data["output_sha256"]) return emptyMap()
            with(proof) {
                if (consent != null) {
                    if (data["source"] != "recorded") return emptyMap()
                    data["consent"] = consent
                }
                if (tool != null || model != null || imitates != null) {
                    if (data["source"] != "synthetic") return emptyMap()
                    tool?.let { data["tool"] = it }
                    model?.let { data["model"] = it }
                    imitates?.let { data["imitates"] = it }
                }
            }
        }
        return data
    }

    private val intakeKeys = fields - setOf("consent", "tool", "model", "imitates")

    // Python json.dumps defaults, ASCII escapes and exact delimiters. Reject duplicate decoded keys.
    private fun parseIntake(text: String): MutableMap<String, String>? {
        var i = 0
        fun take(token: String): Boolean {
            if (!text.startsWith(token, i)) return false
            i += token.length
            return true
        }
        fun string(): String? {
            if (!take("\"")) return null
            val out = StringBuilder()
            while (i < text.length) {
                when (val ch = text[i++]) {
                    '"' -> return out.toString().takeIf { it.toByteArray().toString(Charsets.UTF_8) == it }
                    '\\' -> {
                        val code = text.getOrNull(i++) ?: return null
                        if (code == 'u') {
                            repeat(4) { if (text.getOrNull(i++)?.digitToIntOrNull(16) == null) return null }
                            out.append(text.substring(i - 4, i).toInt(16).toChar())
                        } else {
                            out.append("\"\\\b\u000c\n\r\t".getOrNull("\"\\bfnrt".indexOf(code)) ?: return null)
                        }
                    }
                    in ' '..'~' -> out.append(ch)
                    else -> return null
                }
            }
            return null
        }
        if (!take("{")) return null
        val data = mutableMapOf<String, String>()
        do {
            val key = string() ?: return null
            if (key !in intakeKeys || key in data || !take(": ")) return null
            data[key] = string() ?: return null
        } while (take(", "))
        if (!take("}")) return null
        if (!take("\r\n")) take("\n")
        return data.takeIf { i == text.length && it.keys == intakeKeys }
    }
}

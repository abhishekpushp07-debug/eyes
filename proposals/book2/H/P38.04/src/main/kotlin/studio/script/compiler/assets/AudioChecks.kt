package studio.script.compiler.assets

import java.math.BigDecimal
import java.nio.file.Path
import studio.script.compiler.report.AudioLedger
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Use

internal object AudioChecks {
    data class Target(
        val lufs: BigDecimal?,
        val peakExclusive: BigDecimal,
        val maxBytes: Long,
        val cuePeak: BigDecimal? = null,
    ) {
        init {
            require(maxBytes > 0 && peakExclusive <= BigDecimal.ZERO)
            require(cuePeak == null || (lufs == null && cuePeak + BigDecimal("0.25") < peakExclusive))
        }
    }

    // Voice has a duration-dependent byte limit. Replacement cues use a peak window.
    fun intakeTargets(): Map<Use, Target> = mapOf(
        Use.VOICE to Target(BigDecimal("-19"), BigDecimal("-2"), Long.MAX_VALUE),
        Use.BED to Target(BigDecimal("-29"), BigDecimal("-6"), 700_000),
        Use.TENSION to Target(BigDecimal("-32"), BigDecimal("-6"), 500_000),
        Use.CUE to Target(null, BigDecimal.ZERO, 60_000, cuePeak = BigDecimal("-6")),
    )

    data class Manifest(val issues: Map<String, String>, val packAssets: Map<String, String>?)

    /** One read per take for both the local report and the pack decision. */
    fun checkStaged(
        buildDir: Path,
        stage: Path,
        assets: List<Asset>,
        declarations: Map<String, AudioProvenance.Declaration>,
        noteTags: Map<String, List<String>>,
    ): Manifest {
        val manifest = assets.toList()
        val proofs = declarations.toMap()
        val tags = noteTags.mapValues { it.value.toList() }
        val targets = intakeTargets()
        val issues = linkedMapOf<String, String>()
        val ids = manifest.mapTo(mutableSetOf()) { it.id }
        for (id in tags.keys - ids) issues[id] = "AUDIO_NOTE_INVALID"
        val report = AudioLedger.write(buildDir, manifest) { asset ->
            val data = AudioProvenance.staged(stage, asset, proofs[asset.id])
            check(asset, data, targets, tags[asset.id].orEmpty())?.let { issues[asset.id] = it }
            data
        }
        return Manifest(issues, report.packAssets.takeIf { issues.isEmpty() })
    }

    private val decimal = Regex("-?[0-9]+(?:[.][0-9]+)?")
    private val tag = Regex("([0-9]{1,8})[.]([0-5][0-9])")

    /** Supply every m.ss occurrence, including repeated references to the same take. */
    fun check(asset: Asset, metadata: Map<String, String>?, targets: Map<Use, Target>, noteTags: List<String>): String? {
        val data = metadata?.toMap()
        AudioProvenance.check(asset, data)?.let { return it.name }
        requireNotNull(data)
        val target = targets[asset.use] ?: return "AUDIO_TARGET_MISSING"
        if ((target.lufs == null) != (asset.use == Use.CUE)) return "AUDIO_TARGET_INVALID"
        fun read(key: String) = data.getValue(key).takeIf { it.length <= 32 && decimal.matches(it) }?.toBigDecimal()
        val seconds = read("seconds") ?: return "AUDIO_SIDECAR_INVALID"
        val loudness = read("lufs") ?: return "AUDIO_SIDECAR_INVALID"
        val peak = read("peak") ?: return "AUDIO_SIDECAR_INVALID"
        if (target.lufs != null && (loudness - target.lufs).abs() > BigDecimal("0.5")) return "AUDIO_LOUDNESS"
        if (peak >= target.peakExclusive) return "AUDIO_PEAK"
        if (target.cuePeak != null) {
            if ((peak - target.cuePeak).abs() > BigDecimal("0.25")) return "AUDIO_PEAK"
            if (seconds > BigDecimal("0.4")) return "AUDIO_DURATION_MISMATCH"
        }
        if (asset.bytes > target.maxBytes ||
            (asset.use == Use.VOICE && asset.bytes.toBigDecimal() > seconds * BigDecimal(6000))
        ) return "AUDIO_SIZE"
        for (raw in noteTags) {
            if (asset.use != Use.VOICE) return "AUDIO_NOTE_INVALID"
            val match = tag.matchEntire(raw) ?: return "AUDIO_NOTE_INVALID"
            val (minutes, remainder) = match.destructured
            val expected = minutes.toLong() * 60 + remainder.toLong()
            if (expected == 0L) return "AUDIO_NOTE_INVALID"
            if ((seconds - expected.toBigDecimal()).abs() > BigDecimal.ONE) return "AUDIO_DURATION_MISMATCH"
        }
        return null
    }
}

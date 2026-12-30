package studio.script.compiler.report

import studio.kernel.AssetId
import studio.script.compiler.assets.AudioChecks
import studio.script.compiler.assets.AudioProvenance
import studio.script.compiler.assets.AudioProvenance.Use
import studio.script.compiler.check.HeardAlone

/** Build-only inventory. Keep a row for every binding, even when an asset repeats. */
public object SoundUse {
    public enum class Slot(internal val use: Use) {
        CUE(Use.CUE), TONE(Use.CUE), BED(Use.BED), TENSION(Use.TENSION),
        RINGTONE(Use.CUE), STREAM(Use.CUE), VOICE(Use.VOICE), VOICE_NOTE(Use.VOICE),
    }

    public enum class Source { TITLE, DEFAULT, MISSING }

    internal data class Binding(
        val site: String,
        val slot: Slot,
        val id: String,
        val transcript: String? = null,
        val markedSha256: String? = null,
        val noteTag: String? = null,
    )

    internal data class Clip(
        val asset: AudioProvenance.Asset,
        val sidecar: Map<String, String>?,
        val heard: String?,
    )

    public class Row internal constructor(
        public val site: String,
        public val slot: Slot,
        public val id: String,
        public val source: Source,
        public val problems: List<String>,
    )

    public class Episode internal constructor(public val number: Int, public val rows: List<Row>) {
        private fun assets(test: (Row) -> Boolean) = rows.filter(test).map { it.id }.toSet().size
        private fun defaults(use: Use) = rows.count { it.slot.use == use && it.source == Source.DEFAULT }
        public val present: Int = assets { it.slot.use == Use.VOICE && it.source == Source.TITLE }
        public val owed: Int = assets { it.slot.use == Use.VOICE && it.source == Source.MISSING }
        public val defaultBeds: Int = defaults(Use.BED)
        public val defaultCues: Int = defaults(Use.CUE)
        public val noProvenance: Int = assets { row -> row.problems.any { it in provenanceIssues } }
        public val noDecision: Int = assets { "AUDIO_HEARD_UNDECIDED" in it.problems }
        public val noMarks: Int = assets { "AUDIO_MARKS_MISSING" in it.problems }
    }

    private val provenanceIssues = AudioProvenance.Issue.entries.map { it.name }.toSet()
    private val label = Regex("[A-Za-z0-9_][A-Za-z0-9_./:-]*")

    internal fun collect(
        bindings: Map<Int, List<Binding>>,
        title: List<Clip>,
        studio: List<Clip>,
        targets: Map<Use, AudioChecks.Target>,
    ): List<Episode> {
        fun index(clips: List<Clip>) = clips.associateBy { it.asset.id }.also {
            require(it.size == clips.size) { "Duplicate audio id" }
        }
        val files = index(title)
        val defaults = index(studio)
        require(bindings.isNotEmpty() && bindings.keys.all { it > 0 }) { "Invalid episode inventory" }
        return bindings.toSortedMap().map { (number, uses) ->
            Episode(number, uses.sortedWith(compareBy({ it.site }, { it.slot }, { it.id })).mapNotNull { binding ->
                val (site, slot, id, transcript, marked, tag) = binding
                require(label.matches(site) && label.matches(id)) { "Invalid sound reference" }
                // P29.18 reserves this exact value for an explicitly silent arrival.
                if (slot == Slot.TONE && id == "none") return@mapNotNull null
                val use = slot.use
                val clip = files[id] ?: defaults[id]?.takeIf { use == Use.CUE || use == Use.BED }
                val source = when {
                    clip == null || clip.asset.use != use -> Source.MISSING
                    id in files -> Source.TITLE
                    else -> Source.DEFAULT
                }
                val problems = buildList {
                    if (source == Source.MISSING) {
                        add(when {
                            clip != null -> "AUDIO_USE_MISMATCH"
                            use == Use.VOICE -> "AUDIO_VOICE_OWED"
                            else -> "AUDIO_MISSING"
                        })
                        return@buildList
                    }
                    requireNotNull(clip)
                    val tags = if (slot == Slot.VOICE_NOTE) listOf(tag.orEmpty()) else listOfNotNull(tag)
                    AudioChecks.check(clip.asset, clip.sidecar, targets, tags)?.let { add(it) }
                    val kind = when (use) {
                        Use.VOICE -> HeardAlone.Kind.VOICE
                        Use.CUE -> HeardAlone.Kind.BOUND_CUE
                        Use.BED, Use.TENSION -> HeardAlone.Kind.BED
                    }
                    val sound = HeardAlone.Sound(kind, clip.heard, scriptTranscript = transcript)
                    val result = HeardAlone.check(mapOf(AssetId(id) to sound), release = true)
                    for (error in result.errors) add(error.code.name)
                    if (use == Use.VOICE && marked != clip.asset.sha256) add("AUDIO_MARKS_MISSING")
                }
                Row(site, slot, id, source, problems)
            })
        }
    }
}

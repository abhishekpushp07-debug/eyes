package studio.script.compiler.report

import java.util.Collections

/** One complete season, including empty episodes. Count each emitted blob once per episode. */
public class MediaBudget(episodes: Map<Int, List<Asset>>) {
    public companion object {
        public const val EPISODE_BYTES: Long = 12_000_000
        public const val AVERAGE_BYTES: Long = 8_000_000
        private val digest = Regex("[0-9a-f]{64}")
    }

    /** Measured file facts. A null next size for an image means the last quality rung. */
    public data class Asset(
        val path: String,
        val kind: String,
        val size: Long,
        val sha256: String,
        val nextStepBytes: Long? = null,
    ) {
        init {
            require(path.none { it.isISOControl() || it == '\\' || it == '\u2028' || it == '\u2029' })
            require(path.split('/').none { it.isBlank() || it == "." || it == ".." })
            require(kind in setOf("image", "depth", "voice", "cue", "audio", "model"))
            require(size >= 0 && digest.matches(sha256))
            require(nextStepBytes == null || (kind == "image" && nextStepBytes >= 0))
        }
    }

    public class Episode internal constructor(public val number: Int, files: List<Asset>) {
        /** All measured paths required by this episode, including aliases of the same blob. */
        public val uses: Set<Asset> = Collections.unmodifiableSet(files.toSet())
        public val assets: List<Asset> = Collections.unmodifiableList(
            uses.sortedWith(compareByDescending<Asset> { it.size }.thenBy { it.path }).distinctBy { it.sha256 },
        )
        public val total: Long = assets.fold(0L) { n, asset -> Math.addExact(n, asset.size) }
        public val images: Long = assets.sumOf { if (it.kind == "image") it.size else 0L }
        public val depth: Long = assets.sumOf { if (it.kind == "depth") it.size else 0L }
        public val models: Long = assets.sumOf { if (it.kind == "model") it.size else 0L }
        public val audio: Long = total - images - depth - models
        public val overLimit: Boolean = total > EPISODE_BYTES
    }

    public val rows: List<Episode>
    public val total: Long
    public val overAverage: Boolean

    private val Asset.category: String get() = if (kind == "voice" || kind == "cue") "audio" else kind

    init {
        require(episodes.isNotEmpty())
        val paths = mutableMapOf<String, Asset>()
        val blobs = mutableMapOf<String, Asset>()
        rows = Collections.unmodifiableList(episodes.toSortedMap().map { (number, files) ->
            require(number > 0)
            for (file in files) {
                require(paths.getOrPut(file.path) { file } == file) { "Conflicting media path" }
                val prior = blobs.getOrPut(file.sha256) { file }
                require(
                    prior.size == file.size && prior.category == file.category &&
                        prior.nextStepBytes == file.nextStepBytes,
                ) {
                    "Conflicting media measurements"
                }
            }
            Episode(number, files)
        })
        total = rows.fold(0L) { n, row -> Math.addExact(n, row.total) }
        overAverage = total > AVERAGE_BYTES * rows.size
    }

    public fun fails(release: Boolean): Boolean = release && (overAverage || rows.any { it.overLimit })

    public fun report(): String = buildString {
        appendLine("episode\timages\tdepth\taudio\tmodels\ttotal (bytes)")
        for (row in rows) {
            appendLine("${row.number}\t${row.images}\t${row.depth}\t${row.audio}\t${row.models}\t${row.total}")
        }
        append("season average ${total / rows.size}")
        val remainder = total % rows.size
        if (remainder != 0L) append(" + $remainder/${rows.size}")
        append(" bytes")
        if (overAverage) append(" over $AVERAGE_BYTES bytes")
        appendLine()
        for (row in rows) {
            if (row.overLimit) {
                appendLine("episode ${row.number} over $EPISODE_BYTES bytes, largest assets")
                for (asset in row.assets.take(5)) appendLine("${asset.size}\t${asset.path}")
            }
            val imagePaths = row.uses.asSequence().filter { it.kind == "image" }
                .groupBy({ it.sha256 }, { it.path })
            for (image in row.assets) {
                if (image.kind != "image") continue
                val next = image.nextStepBytes
                val saving = when {
                    next == null -> "last rung"
                    next > image.size -> "adds ${next - image.size} bytes"
                    else -> "saves ${image.size - next} bytes"
                }
                appendLine("episode ${row.number}\t${image.path}\tnext quality step $saving")
                for (path in imagePaths.getValue(image.sha256).sorted()) {
                    if (path == image.path) continue
                    appendLine("episode ${row.number}\t$path\tshares quality step with ${image.path}")
                }
            }
        }
    }
}

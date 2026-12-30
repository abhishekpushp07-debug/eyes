package studio.script.compiler.incremental

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Collections

internal data class EpisodeSummary(
    val pins: Set<String> = emptySet(),
    val flags: Set<String> = emptySet(),
    val threads: Set<String> = emptySet(),
) {
    // Consumers must see the same iteration order on cold and warm builds.
    fun canonical(): EpisodeSummary {
        fun freeze(values: Set<String>) = Collections.unmodifiableSet(values.toSortedSet())
        return EpisodeSummary(freeze(pins), freeze(flags), freeze(threads))
    }

    fun visibleTo(reads: EpisodeSummary?) = if (reads == null) this else EpisodeSummary(
        pins intersect reads.pins, flags intersect reads.flags, threads intersect reads.threads,
    ).canonical()
}

// Supply these together from one immutable producer revision if a consumer reads
// ordered options or prior membership. An empty override is different from no override.
// The history is required even when its complete representation is a zero-byte file.
internal data class ProjectionFiles(val options: File, val history: File, val overrideFile: File? = null) {
    fun snapshot(read: (File) -> InputSnapshot = ::InputSnapshot) =
        ProjectionInputs(read(options), read(history), overrideFile?.let(read))
}

internal data class ProjectionInputs(val options: InputSnapshot, val history: InputSnapshot, val overrideData: InputSnapshot?)

// Supply stable writer-relative names when lowering emits source references.
internal data class SourceNames(val script: String, val bindings: String)

internal data class EpisodeSource(
    val id: String,
    val script: File,
    val bindings: File,
    // The caller must include possible reads of names that do not exist yet. Null observes all.
    val reads: EpisodeSummary? = null,
    // Supply the complete current register rows this consumer can inspect, including duplicates
    // and destinations. Null means the compiler reads no inventory beyond the name summaries.
    val inventory: File? = null,
    val projection: ProjectionFiles? = null,
    val sourceNames: SourceNames? = null,
    // Physical AST item index, independent of prompt text and binding table order.
    val questionInventories: Map<Int, File> = emptyMap(),
)

internal data class CompileInputs(
    val id: String,
    val script: InputSnapshot,
    val bindings: InputSnapshot,
    val manifest: InputSnapshot,
    val cast: InputSnapshot,
    val earlier: Map<String, EpisodeSummary>,
    val inventory: InputSnapshot? = null,
    val projection: ProjectionInputs? = null,
    val sourceNames: SourceNames? = null,
    val questionInventories: Map<Int, InputSnapshot> = emptyMap(),
)

// Lowering supplies a complete, ordered encoding independent of any proposed links.
// Even a zero-choice result needs an explicit encoding. The cache has no schema for it.
internal class OrderedWitness(val generation: String, val packDigest: String, bytes: ByteArray) {
    private val content = bytes.copyOf()
    fun bytes(): ByteArray = content.copyOf()
    fun matches(key: String, pack: ByteArray): Boolean =
        content.isNotEmpty() && generation == key && packDigest == InputHashes.sha256(pack).toHexString()
}

internal data class CompiledEpisode(
    val pack: ByteArray,
    val summary: EpisodeSummary,
    val witness: OrderedWitness? = null,
)

internal class WitnessedPack(private val content: ByteArray, val witness: OrderedWitness) {
    val pack: ByteArray get() = content.copyOf()
}

/**
 * A disposable sibling of the build output. The caller supplies episodes in season order
 * and bumps compilerVersion whenever compiler behavior or pack options change.
 * The compiler must be deterministic and use only the supplied inputs.
 */
internal class CompileCache(output: File, private val compilerVersion: String) {
    private val directory = File(output.absoluteFile.parentFile, ".${output.name}.compile-cache")

    fun build(
        manifest: File,
        cast: File,
        episodes: List<EpisodeSource>,
        compile: (CompileInputs) -> CompiledEpisode,
        checkSeason: (Map<String, EpisodeSummary>) -> Unit,
    ): Map<String, ByteArray> = buildEpisodes(
        manifest, cast, episodes, false, { inputs, _ -> compile(inputs) }, checkSeason,
    ).mapValues { it.value.pack }

    /**
     * Opt in for a season requiring evidence. The producer must bind the evidence at lowering
     * time to the supplied input generation and to its actual pack. Never relabel an old result.
     * All rule inputs must be snapshotted. The generation identifies content, not a build counter.
     */
    fun buildWithWitness(
        manifest: File,
        cast: File,
        episodes: List<EpisodeSource>,
        compile: (inputs: CompileInputs, generation: String) -> CompiledEpisode,
        checkSeason: (Map<String, EpisodeSummary>) -> Unit,
    ): Map<String, WitnessedPack> = buildEpisodes(
        manifest, cast, episodes, true, compile, checkSeason,
    ).mapValues { (_, episode) -> WitnessedPack(episode.pack, checkNotNull(episode.witness)) }

    // Share register and projection files within one capture, never across saves or rechecks.
    private class Capture(manifest: File, cast: File) {
        private val shared = mutableMapOf<String, InputSnapshot>()
        private fun read(file: File) = shared.getOrPut(file.path) { InputSnapshot(file) }
        private val title = read(manifest)
        private val actors = read(cast)

        fun snapshot(source: EpisodeSource) = with(source) {
            val questions = questionInventories.toSortedMap().mapValues { (index, file) ->
                if (index < 0) throw IOException("Negative question index in $id")
                read(file)
            }
            CompileInputs(
                id, InputSnapshot(script), InputSnapshot(bindings), title, actors, emptyMap(),
                inventory?.let(::read), projection?.snapshot(::read), sourceNames,
                Collections.unmodifiableMap(questions),
            )
        }
    }

    private fun CompileInputs.withEarlier(
        summaries: Map<String, EpisodeSummary>, reads: EpisodeSummary?,
    ): CompileInputs {
        val visible = summaries.mapValues { it.value.visibleTo(reads) }
            .filterValues { it != EpisodeSummary() }
        return copy(earlier = Collections.unmodifiableMap(visible))
    }

    // Reuse exactly the same projection and dependency rules as lowering. A changed
    // producer fails its own comparison before its old summary can be used downstream.
    internal fun matchesPlan(
        manifest: File, cast: File, episodes: List<EpisodeSource>,
        expected: List<Pair<String, String>>, summaries: Map<String, EpisodeSummary>,
    ): Boolean {
        return try {
            val capture = Capture(manifest, cast)
            val earlier = linkedMapOf<String, EpisodeSummary>()
            if (episodes.size != expected.size) return false
            for ((index, episode) in episodes.withIndex()) {
                val (id, key) = expected[index]
                if (id != episode.id) return false
                val inputs = capture.snapshot(episode).withEarlier(earlier, episode.reads?.canonical())
                if (InputHashes.key(compilerVersion, inputs, true).toHexString() != key) return false
                earlier[id] = summaries.getValue(id)
            }
            true
        } catch (_: IOException) {
            false // The editor may have removed or replaced a required file.
        }
    }

    private fun buildEpisodes(
        manifest: File,
        cast: File,
        episodes: List<EpisodeSource>,
        witnessed: Boolean,
        compile: (CompileInputs, String) -> CompiledEpisode,
        checkSeason: (Map<String, EpisodeSummary>) -> Unit,
    ): Map<String, CompiledEpisode> {
        val sources = episodes.map { it.copy(reads = it.reads?.canonical()) }
        require(sources.distinctBy { it.id }.size == sources.size) { "Duplicate episode id" }
        val capture = Capture(manifest, cast)
        // Finish reading the ordered season before the first lowering callback can start another save.
        val snapshots = sources.map(capture::snapshot)
        val summaries = linkedMapOf<String, EpisodeSummary>()
        val results = linkedMapOf<String, CompiledEpisode>()
        for ((index, episode) in sources.withIndex()) {
            val inputs = snapshots[index].withEarlier(summaries, episode.reads)
            val key = InputHashes.key(compilerVersion, inputs, witnessed)
            val file = File(directory, InputHashes.slot(episode.id))
            val generation = key.toHexString()
            val result = read(file, key, witnessed) ?: compile(inputs, generation).let {
                // The producer may reuse its buffer for the next episode.
                it.copy(pack = it.pack.copyOf())
            }.also {
                if (witnessed) {
                    check(it.witness?.matches(generation, it.pack) == true) {
                        "Missing or mismatched producer witness for ${episode.id}"
                    }
                } else {
                    check(it.witness == null) { "Use buildWithWitness to retain producer evidence" }
                }
                store(file, key, it)
            }
            results[episode.id] = result
            summaries[episode.id] = result.summary.canonical()
        }
        checkSeason(Collections.unmodifiableMap(summaries))
        return results
    }

    // One checksum and one replacement cover the key, summary, optional evidence and pack.
    private fun read(file: File, key: ByteArray, witnessed: Boolean): CompiledEpisode? {
        if (!file.isFile) return null
        return try {
            file.inputStream().buffered().use { stream ->
                val checksum = ByteArray(32)
                DataInputStream(stream).readFully(checksum)
                val payload = stream.readBytes()
                if (!InputHashes.sha256(payload).contentEquals(checksum)) return null
                val input = DataInputStream(payload.inputStream())
                val storedKey = ByteArray(key.size)
                input.readFully(storedKey)
                if (!key.contentEquals(storedKey)) return null
                fun names(): Set<String> {
                    val count = input.readInt()
                    if (count !in 0..(input.available() / 2)) throw IOException("Invalid summary")
                    return buildSet { repeat(count) { add(input.readUTF()) } }
                }
                val summary = EpisodeSummary(names(), names(), names())
                val witness = if (witnessed) {
                    val generation = input.readUTF()
                    val digest = input.readUTF()
                    val size = input.readInt()
                    if (size !in 1..input.available()) return null
                    OrderedWitness(generation, digest, ByteArray(size).also(input::readFully))
                } else null
                val pack = input.readBytes()
                if (witness != null && !witness.matches(key.toHexString(), pack)) return null
                CompiledEpisode(pack, summary, witness)
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun store(file: File, key: ByteArray, result: CompiledEpisode) {
        try {
            val buffer = ByteArrayOutputStream()
            DataOutputStream(buffer).use { out ->
                out.write(key)
                out.writeSummary(result.summary)
                result.witness?.let {
                    out.writeUTF(it.generation)
                    out.writeUTF(it.packDigest)
                    val evidence = it.bytes()
                    out.writeInt(evidence.size)
                    out.write(evidence)
                }
                out.write(result.pack)
            }
            val payload = buffer.toByteArray()
            val parent = Files.createDirectories(directory.toPath())
            val temp = Files.createTempFile(parent, "entry-", ".tmp")
            try {
                Files.newOutputStream(temp).buffered().use { out ->
                    out.write(InputHashes.sha256(payload))
                    out.write(payload)
                }
                try {
                    Files.move(temp, file.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp, file.toPath(), REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temp)
            }
        } catch (_: IOException) {
            // An unavailable cache must not prevent a successful compilation.
        }
    }
}

package studio.script.compiler.emit

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TitleWalker
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.readBytes

/** What `tools/assets/soundprint.py` measured when it put a recording together. Only the compiler reads it. */
@Serializable
@Suppress("LongParameterList")
internal data class BenchSidecar(
    val lengthMs: Long,
    val channels: Int,
    /** SHA-256 of the layered file, of the plain note and, in [layers], of each picture. */
    val sum: String,
    val note: String,
    /** Where the hum of the room does not run on. */
    val breaks: List<Long>,
    val layers: List<Layer>,
) {
    @Serializable
    internal data class Layer(
        val kind: LayerKind,
        val left: Int,
        val right: Int,
        val picture: String,
        val sum: String,
        val sides: List<Louder>,
    ) {
        /** Which side is the louder one while [mark] lasts, one stretch after the other. */
        fun louder(mark: SoundMark): List<Louder> =
            sides
                .map { Louder(maxOf(it.from, mark.fromMs), minOf(it.to, mark.toMs), it.side) }
                .filter { it.from < it.to }
    }

    /** From one millisecond to a later one [side] is clearly the louder of the two. */
    @Serializable
    internal data class Louder(
        val from: Long,
        val to: Long,
        val side: SoundSide,
    ) {
        val lasts: Long get() = to - from
    }

    fun bench(
        note: AssetId,
        marks: List<SoundMark>,
    ): SoundBench {
        val apart = layers.map { SoundLayer(it.kind, it.left, it.right, AssetId(it.picture)) }
        return SoundBench(note, layered(note), lengthMs, apart, marks)
    }
}

/** The title knows a recording by the name of its plain note. */
private fun layered(note: AssetId) = AssetId("${note.value}-layers")

/** The recordings of a title that can be taken apart. Each fault names the file it is in and the way out of it. */
internal class BenchFiles(
    private val dir: Path,
) {
    private val files by lazy { TitleWalker.files(dir) }

    /** Null when the tool never measured this recording, or somebody wrote into what it measured. */
    fun sidecar(note: AssetId): BenchSidecar? =
        try {
            val raw = find("bench", "${layered(note)}.bench.json")?.readBytes()
            raw?.let { Json.decodeFromString<BenchSidecar>(it.decodeToString()) }?.takeIf {
                it.bench(note, emptyList()).valid()
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The files nobody types, with their kind: the writer names the note, and with it layers and pictures are in use. */
    fun behind(note: AssetId): Map<AssetId, String> {
        val bench = sidecar(note)?.bench(note, emptyList()) ?: return emptyMap()
        return bench.layers.associate { it.picture to "image" } + (bench.file to "bench")
    }

    fun check(note: AssetId): List<Problem> {
        val name = "${layered(note)}.ogg"
        val file = find("bench", name) ?: return listOf(fault(dir.resolve("assets/audio/bench/$name"), "is not there"))
        val sound = file.readBytes()
        val facts = header("bench", sound) ?: return listOf(fault(file, "is not a whole Opus file"))
        spoiled(facts, sound.size)?.let { return listOf(fault(file, it)) }
        val measured =
            sidecar(note) ?: return listOf(fault(file, "has no measurements beside it, or they cannot be read"))
        if (digest(sound) != measured.sum) return listOf(fault(file, "is not the file that was measured"))
        // The strip, its pictures and every mark go by the measured length, and the sound by that of the file.
        if (facts.durationMs != measured.lengthMs) {
            val wrong = "runs for ${facts.durationMs} ms, and its measurements say ${measured.lengthMs} ms"
            return listOf(fault(file, wrong))
        }
        return listOfNotNull(plain(note, measured)) + measured.layers.mapNotNull { drawn(it, file, measured.lengthMs) }
    }

    private fun find(
        kind: String,
        name: String,
    ): Path? = files.firstOrNull { it.name == name && it.parent?.parent?.name == kind }

    private fun spoiled(
        facts: AssetFacts,
        size: Int,
    ): String? =
        when {
            facts.channels < SoundBench.CHANNELS -> "has ${facts.channels} of 5 channels: its layers are not apart"
            facts.channels > SoundBench.CHANNELS -> "has ${facts.channels} channels, more than a phone must play"
            facts.durationMs > SoundBench.MAX_MS -> "runs for ${facts.durationMs / SECOND} s, and a bench takes 600 s"
            size * BITS > facts.durationMs * MAX_RATE -> "has more than $MAX_RATE kbps"
            else -> null
        }

    private fun plain(
        note: AssetId,
        measured: BenchSidecar,
    ): Problem? {
        val name = "$note.ogg"
        val file = find("voice", name) ?: return fault(dir.resolve("assets/audio/voice/$name"), "is not there")
        return if (digest(file.readBytes()) == measured.note) null else fault(file, "is not the note of these layers")
    }

    /** One column for 20 ms, folded into rows. A picture that is short would stand still while the sound goes on. */
    private fun drawn(
        layer: BenchSidecar.Layer,
        sound: Path,
        lengthMs: Long,
    ): Problem? {
        val name = "${layer.picture}.webp"
        val file = find("img", name) ?: return fault(sound, "has lost $name, the picture of ${layer.kind}")
        val bytes = file.readBytes()
        val columns = -(-lengthMs).floorDiv(SoundBench.FRAME_MS)
        val rows = -(-columns).floorDiv(COLUMNS)
        val facts = header("image", bytes)
        return when {
            facts?.width != COLUMNS || facts.height.toLong() != rows * ROW -> {
                fault(file, "is ${facts?.width} x ${facts?.height}, and this length takes $COLUMNS x ${rows * ROW}")
            }

            digest(bytes) != layer.sum -> {
                fault(file, "is not the picture of this recording")
            }

            else -> {
                null
            }
        }
    }

    private fun header(
        kind: String,
        bytes: ByteArray,
    ): AssetFacts? =
        try {
            AssetHeaders.inspect(kind, bytes)
        } catch (_: RuntimeException) {
            null
        }

    private fun fault(
        file: Path,
        wrong: String,
    ): Problem {
        val message = "${file.name} $wrong. Run tools/assets/soundprint.py again and take all the files it writes"
        val ref = SourceRef(dir.relativize(file).invariantSeparatorsPathString, FIRST)
        return Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, message, ref)
    }

    private companion object {
        const val FIRST = 1
        const val BITS = 8
        const val SECOND = 1000
        const val MAX_RATE = 96L
        const val COLUMNS = 2000
        const val ROW = 128
    }
}

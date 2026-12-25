package studio.media.audio

import java.io.File

/** Already verified, cache-local files. Names in the title manifest are never file paths. */
@Suppress("LongParameterList")
public data class SoundFile(
    val file: File,
    val gain: Float,
    val start: Long,
    val end: Long,
    val overlap: Long,
    val decodedBytes: Long,
) {
    internal fun layer(id: String): Layer = Layer(file.toURI().toString(), gain, Bed(id, start, end, overlap))
}

public data class SoundSet(
    val cues: Map<String, SoundFile> = emptyMap(),
    val beds: Map<String, SoundFile> = emptyMap(),
    val pressure: SoundFile? = null,
    val contacts: Map<String, String> = emptyMap(),
) {
    internal fun layers(): Map<String, Layer> =
        buildMap {
            putAll(studioBeds())
            for ((id, track) in beds) put(id, track.layer(id))
            pressure?.let { put(PRESSURE, it.layer(PRESSURE)) }
        }
}

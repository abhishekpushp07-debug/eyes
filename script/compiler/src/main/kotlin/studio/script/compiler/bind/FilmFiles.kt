package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.compiler.assets.FilmReading
import studio.script.compiler.assets.readFilm
import studio.script.compiler.emit.byteLimit
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.read.TomlSource
import studio.script.model.story.FrameClock
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

private const val CLIP = "clip"
private const val UNKNOWN_MS = 0L

/** What only the folder of a title knows about its film. */
internal class FilmFiles(
    private val titleDir: Path,
) {
    private val clips by lazy {
        TitleWalker.files(titleDir).filter { it.startsWith(titleDir.resolve("assets/$CLIP")) }
    }

    /**
     * Whose face and voice the owner allows on film. The word `filmed` stays in the cast file: it is no part of the
     * story, so no player ever gets it.
     */
    val people: Set<ContactId> by lazy {
        val cast = TomlSource.read(titleDir.resolve("cast.toml")).getOrNull()?.data
        (cast?.get("contacts") as? JsonArray)
            .orEmpty()
            .filterIsInstance<JsonObject>()
            .filter { it["filmed"] == JsonPrimitive(true) }
            .mapNotNullTo(mutableSetOf()) { person -> (person["id"] as? JsonPrimitive)?.let { ContactId(it.content) } }
    }

    /** Counted from the frames. Unknown while there is no file, or none with one whole rate. */
    fun lengthMs(clip: AssetId): Long {
        val file = clips.firstOrNull { it.fileName.toString() == "$clip.mp4" } ?: return UNKNOWN_MS
        return try {
            if (Files.size(file) > byteLimit(CLIP, file.fileName.toString())) return UNKNOWN_MS
            val time = (readFilm(Files.readAllBytes(file)) as? FilmReading.Film)?.header?.time
            time?.fps?.let { FrameClock.of(time.frames, it) }?.durationMs ?: UNKNOWN_MS
        } catch (_: IOException) {
            UNKNOWN_MS
        }
    }
}

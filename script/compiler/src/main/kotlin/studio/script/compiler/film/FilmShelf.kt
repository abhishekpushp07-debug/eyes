package studio.script.compiler.film

import studio.kernel.AssetId
import studio.script.compiler.assets.FilmHeader
import studio.script.compiler.assets.FilmKind
import studio.script.compiler.assets.FilmReading
import studio.script.compiler.assets.FilmSize
import studio.script.compiler.assets.faults
import studio.script.compiler.assets.readFilm
import studio.script.compiler.assets.samePictures
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetHeaders
import studio.script.compiler.emit.MAX_ASSET_BYTES
import studio.script.compiler.read.TitleWalker
import studio.script.model.story.FilmStrip
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.math.abs

private const val NONE = 0

/** The files of a title by their names, which are unique as asset ids are. */
internal class FilmShelf(
    titleDir: Path,
) {
    private val files = TitleWalker.files(titleDir).associateBy { it.name }

    fun files(row: FilmRow): FilmFiles =
        FilmFiles(
            read("${row.id}.mp4")?.let(::readFilm),
            read("${row.id}.large.mp4")?.let(::readFilm),
            read("${row.strip.sheet}.webp")?.let(::picture),
        )

    /** Whether a film of this name lies among the pictures and films of the title. */
    operator fun contains(film: AssetId): Boolean = "$film.mp4" in files

    private fun read(name: String): ByteArray? =
        files[name]?.takeIf { Files.size(it) <= MAX_ASSET_BYTES }?.let(Files::readAllBytes)

    /** A file that is no picture is reported where the assets are read. */
    private fun picture(bytes: ByteArray): AssetFacts? =
        try {
            AssetHeaders.inspect("image", bytes)
        } catch (_: RuntimeException) {
            null
        }
}

/** What lies in the folders for one film. Null is a file that is not made yet. */
internal class FilmFiles(
    private val small: FilmReading?,
    private val large: FilmReading?,
    private val sheet: AssetFacts?,
) {
    val header: FilmHeader? = (small as? FilmReading.Film)?.header

    fun faults(kind: FilmKind): List<String> {
        val one = small?.faults(FilmSize.SMALL, kind).orEmpty().map { "$it: ${it.meaning}" }
        val two = large?.faults(FilmSize.LARGE, kind).orEmpty().map { "$it: ${it.meaning}, in the large file" }
        val pair = if (small == null || large == null) null else samePictures(small, large)
        return one + two + listOfNotNull(pair?.let { "$it: ${it.meaning}" })
    }

    /** Cut into other rows and columns than the sheet has, every still would hold parts of two. */
    fun strip(said: FilmStrip): String? {
        val film = header?.picture ?: return null
        if (sheet == null || minOf(said.columns, said.rows) <= NONE) return null
        val (wide, high) = (sheet.width / said.columns) to (sheet.height / said.rows)
        val even = wide * said.columns == sheet.width && high * said.rows == sheet.height
        val shaped = abs(wide * film.height - high * film.width) <= maxOf(film.width, film.height)
        val row = "the row says ${said.columns} by ${said.rows} stills"
        val fits = "$row, the sheet has ${sheet.width} by ${sheet.height} pixels"
        return fits.takeUnless { even && shaped }
    }
}

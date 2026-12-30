package studio.script.compiler

import studio.kernel.Problem
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One evening with one thread, for whatever a film or a wall needs. The test writes the script and the binding. */
@Suppress("MagicNumber") // Offsets of the extended WebP header.
internal class FilmTitle(
    story: String,
    private val bind: String,
) {
    private val folder: Path = createTempDirectory("film")

    init {
        val season = folder.resolve("seasons/s1").createDirectories()
        folder.resolve("title.toml").writeText(TITLE)
        folder.resolve("cast.toml").writeText(CAST)
        season
            .resolve(
                "e1.story",
            ).writeText(
                "= EP 1 | The Depot | 07 Oct 2031 | Somebody was here.\n$story! 17:30 · Radio · The depot is closed.\n",
            )
        season.resolve("e1.bind.toml").writeText(bind)
    }

    val source: TitleSource by lazy { assertNotNull(ManifestReader.read(folder).getOrNull()) }

    /** Every text to change must be there once, or the test would prove nothing. */
    fun change(
        old: String,
        new: String,
    ): FilmTitle {
        assertEquals(1, bind.split(old).size - 1, "the binding has to hold once: $old")
        folder.resolve("seasons/s1/e1.bind.toml").writeText(bind.replace(old, new))
        return this
    }

    fun put(
        path: String,
        bytes: ByteArray,
    ): FilmTitle {
        folder.resolve(path).apply { parent.createDirectories() }.writeBytes(bytes)
        return this
    }

    /** One of the films this module keeps for its tests. */
    fun film(
        name: String,
        file: String,
    ): FilmTitle = put("assets/clip/e1/$name", film(file))

    /** A picture of this size and nothing else. */
    fun picture(
        name: String,
        width: Int,
        height: Int,
    ): FilmTitle {
        val bytes = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
        bytes
            .put("RIFF".toByteArray())
            .putInt(22)
            .put("WEBPVP8X".toByteArray())
            .putInt(10)
            .putInt(0)
        bytes.putInt(width - 1).position(27)
        bytes.putShort((height - 1).toShort())
        return put("assets/img/e1/$name.webp", bytes.array())
    }

    fun season(): CheckedSeason = checkSeason(source, source.manifest.seasons.single())

    fun pack(): EpisodePack = packs().single()

    fun packs(): List<EpisodePack> {
        val season = season()
        assertEquals(emptyList(), season.faults())
        return season.episodes.map { it.pack }
    }

    fun faults(): List<Problem> = season().faults()

    /** Every ending of a season asks for more than this evening has. */
    private fun CheckedSeason.faults() = problems.filterNot { "Failed hook" in it.message }

    companion object {
        fun film(file: String): ByteArray =
            Files.readAllBytes(Fixtures.repoRoot().resolve("script/compiler/src/test/resources/film/$file"))

        val TITLE =
            """
            id = "depot"
            name = "The Depot"
            version = 1
            engineApi = 1
            locale = "en"
            blurb = "Somebody was here."
            [[seasons]]
            id = "s1"
            name = "One Evening"
            episodes = [{id="e1", number=1, file="e1.story", name="The Depot"}]
            [vocab]
            me = "ME"
            tools = {}
            unknownToken = "unsure"
            appNames = []
            replyPrompts = ["Reply"]
            saidWords = ["you"]
            actionWords = ["look"]
            [[apps]]
            id = "chat"
            kind = "chat"
            label = "Talk"
            [[apps]]
            id = "radio"
            kind = "external"
            label = "Radio"
            """.trimIndent()

        private val CAST =
            """
            [phone]
            owner = "Ash"
            [[contacts]]
            id = "ash"
            name = "Ash"
            aliases = ["ME"]
            kind = "ME"
            [[contacts]]
            id = "brae"
            name = "Brae"
            [[threads]]
            id = "brae"
            written = "Brae"
            title = "Brae"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "brae"]
            """.trimIndent()
    }
}

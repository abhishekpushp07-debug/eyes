package studio.desk

import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.isRegularFile

/** A copy of the little title in which no question knows yet what is touched for its answers. It has a photograph, a clip and a paper. */
@Suppress("MagicNumber")
internal class MiniCopy(
    val home: Path,
) {
    val folder: Path = home.resolve("titles/mini")
    val binding: Path = folder.resolve("seasons/s1/e1.bind.toml")
    private val script = Files.readAllLines(folder.also(::fill).resolve("seasons/s1/e1.story"))

    /** The line of the script that begins so, counted from one. */
    fun line(start: String): Int = script.indexOfFirst { it.startsWith(start) }.also { check(it >= 0) { start } }.inc()

    fun text(): String = Files.readString(binding)

    /** Every file of the title and what is in it. */
    fun all(): Map<String, String> =
        Files.walk(folder).use { files ->
            files.toList().filter { it.isRegularFile() }.associate {
                folder.relativize(it).toString() to Files.readAllBytes(it).contentHashCode().toString()
            }
        }

    private fun fill(folder: Path) {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        check(mini.toFile().copyRecursively(folder.toFile()))
        resource("gate.webp", folder.resolve("assets/img/e1/return-gate.webp"))
        val clips = folder.resolve("assets/clip/e1").createDirectories()
        // A real film of 105 frames, for the compiler looks into it.
        Files.copy(
            Fixtures.repoRoot().resolve("titles/_fixtures/p54/assets/clip/e1/yard.mp4"),
            clips.resolve("hall.mp4"),
        )
        Files.writeString(folder.resolve("files.toml"), FILES)
        val rows = Files.readString(binding).split(Regex("(?=^\\[\\[)", RegexOption.MULTILINE))
        val open = rows.filterNot { it.startsWith("[[choice.option]]") || it.startsWith("[[art.regions]]") }
        Files.writeString(binding, open.joinToString("") + PAPERS)
    }

    private fun resource(
        name: String,
        to: Path,
    ) {
        to.parent.createDirectories()
        checkNotNull(javaClass.getResourceAsStream("/studio/$name")).use { Files.copy(it, to) }
    }

    private companion object {
        val FILES =
            """
            [[folder]]
            id = "desk"
            name = "Desk"
            [[file]]
            id = "slip"
            folder = "desk"
            name = "Slip"
            kind = "document"
            date = "28 Feb 2028"
            doc = "slip-text"
            visibleFrom = "always"
            [[file]]
            id = "doors"
            folder = "desk"
            name = "Doors"
            kind = "log"
            date = "28 Feb 2028"
            log = "door-log"
            visibleFrom = "always"
            """.trimIndent()
        val PAPERS =
            """
            [[film]]
            id = "hall"
            size = { frames = 105, fps = 15 }
            poster = "hall-poster"
            strip = { sheet = "hall-strip", columns = 4, rows = 6 }

            [[doc]]
            id = "slip-text"
            template = "typed"
            pages = ["West Library\nReturned at Slot B, 23.58", "Card \"104\", blue\nThe hatch is locked at midnight"]
            [[log]]
            id = "door-log"
            rows = [{ time = "23:40", text = "Gate shut" }, { time = "23:48", text = "Hatch opened" }]

            """.trimIndent()
    }
}

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Base64
import javax.imageio.ImageIO

internal data class StoryboardView(val language: String, val shape: String, val theme: String, val route: Path? = null)

internal enum class Moment { OPEN, PIN, QUESTION, SCENE, TIMED, END }

// A key identifies one arrival, surface or beat across redraws.
internal data class Shot(val kind: Moment, val key: String, val line: Int, val capture: () -> BufferedImage)

internal object StoryboardTask {
    fun write(
        project: Path,
        output: Path,
        lines: List<String>,
        view: StoryboardView,
        replay: (StoryboardView) -> Sequence<Shot>,
    ) {
        val root = project.toRealPath()
        require(project.toAbsolutePath() == root && root.none { it.toString().lowercase() in setOf("titles", "docs") })
        val build = root.resolve("build")
        val page = build.resolve("storyboard.html")
        require(output.toAbsolutePath() == page)
        require(listOf(view.language, view.shape, view.theme).all { it.isNotBlank() })
        if (Files.notExists(build, NOFOLLOW_LINKS)) Files.createDirectory(build)
        require(Files.isDirectory(build, NOFOLLOW_LINKS))
        require(Files.notExists(page, NOFOLLOW_LINKS) || Files.isRegularFile(page, NOFOLLOW_LINKS))

        val temp = Files.createTempFile(build, ".storyboard-", ".tmp")
        try {
            Files.newBufferedWriter(temp).use { html ->
                html.appendLine("<!doctype html><meta charset=utf-8><title>Storyboard</title>")
                html.appendLine("""<meta http-equiv="Content-Security-Policy" """ +
                    """content="default-src 'none'; img-src data:">""")
                val seen = mutableMapOf<Pair<Moment, String>, Int>()
                var previous: Pair<Moment, String>? = null
                for (shot in replay(view)) {
                    val id = shot.kind to shot.key
                    if (id == previous && seen[id] == shot.line) continue
                    require(previous?.first != Moment.END && (shot.kind == Moment.OPEN) == seen.isEmpty())
                    previous = id
                    require(shot.key.isNotBlank() && shot.line in 1..lines.size)
                    val old = seen.putIfAbsent(id, shot.line)
                    require(old == null || old == shot.line) { "Inconsistent source reference" }
                    if (old != null) continue

                    val line = lines[shot.line - 1]
                    require(line.isNotBlank() && '\n' !in line && '\r' !in line)
                    val caption = line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    val png = ByteArrayOutputStream()
                    check(ImageIO.write(shot.capture(), "png", png))
                    val image = Base64.getEncoder().encodeToString(png.toByteArray())
                    html.append("""<figure><img alt="${shot.kind} ${shot.line}" """)
                    html.appendLine("""src="data:image/png;base64,$image">""")
                    html.appendLine("<figcaption>${shot.line} · <code dir=auto>$caption</code></figcaption></figure>")
                }
                require(previous?.first == Moment.END) { "Incomplete route" }
            }
            Files.move(temp, page, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}

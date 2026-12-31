package studio.script.compiler.read

import studio.script.compiler.emit.Missing
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.invariantSeparatorsPathString

/** The compiler and packager share a deterministic allow-list. Directory links are never followed. */
public object TitleWalker {
    private val manifests =
        setOf(
            "title.toml",
            "cast.toml",
            "rules.toml",
            "clues.toml",
            "lexicon.toml",
            "seeds.toml",
            "files.toml",
            "sounds.toml",
        )
    private val folders = setOf("seasons", "assets", "book")

    /** What a tool or a writer keeps beside a file. The game never reads it. */
    private val records = listOf(".md", ".paper.toml", Missing.RECORD_FILE)

    /** What a computer leaves in a folder by itself, as Word leaves `~$` while a page is open. Nobody has put it there. */
    private val leavings = setOf("thumbs.db", "ehthumbs.db", "desktop.ini", "icon\r")
    private const val SLUG = "[a-z0-9]+(?:-[a-z0-9]+)*"

    /** One line per road. The packager's list in StudioTitlePackPlugin must name the same roads. */
    private val roads =
        listOf(
            Regex("""book/$SLUG\.toml"""),
            Regex("""seasons/[^/]+/[^/]+\.(?:txt|story|bind\.toml)"""),
            Regex("""assets/img/e[0-9]+/[^/]+\.webp"""),
            Regex("""assets/audio/(?:cue|voice/e[0-9]+)/[^/]+\.ogg"""),
            Regex("""assets/audio/voice/e[0-9]+/[^/]+\.peaks\.json"""),
            Regex("""assets/model/[^/]+\.glb"""),
            Regex("""assets/doc/[^/]+\.toml"""),
            Regex("""assets/clip/e[0-9]+/$SLUG(?:\.large)?\.mp4"""),
            Regex("""assets/place/$SLUG\.(?:glb|json|webp)"""),
            Regex("""assets/audio/bench/e[0-9]+/$SLUG\.(?:ogg|bench\.json)"""),
        )

    public fun files(titleDir: Path): List<Path> = walk(titleDir, ::allowed)

    /** Files that no road leads to, such as a film in the wrong folder: the player would never see them. Notes may lie anywhere. */
    internal fun strays(titleDir: Path): List<Path> =
        walk(titleDir) {
            !allowed(it) && records.none(it::endsWith) && looked(it.substringBefore('/', ""))
        }

    private fun looked(folder: String) = folder in setOf("assets", "book") || misspelt(folder)

    /** `Book`, `books` or `asset`: he meant one of ours, and everything in it would be lost without a word. */
    private fun misspelt(folder: String) = folder !in folders && folders.any { it.stem() == folder.stem() }

    private fun String.stem() = lowercase().removeSuffix("s")

    private fun walk(
        titleDir: Path,
        chosen: (String) -> Boolean,
    ): List<Path> {
        if (!Files.isDirectory(titleDir, NOFOLLOW_LINKS)) return emptyList()
        val selected = mutableListOf<Path>()
        Files.walkFileTree(
            titleDir,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    dir: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (dir == titleDir) return FileVisitResult.CONTINUE
                    val name = dir.fileName.toString()
                    if (hidden(name) || name.equals("builders", ignoreCase = true)) return FileVisitResult.SKIP_SUBTREE
                    if (dir.parent == titleDir && name !in folders &&
                        !misspelt(name)
                    ) {
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (attrs.isRegularFile && !hidden(file.fileName.toString())) {
                        val relative = titleDir.relativize(file).invariantSeparatorsPathString
                        if (chosen(relative)) selected.add(file)
                    }
                    return FileVisitResult.CONTINUE
                }
            },
        )
        return selected.sortedBy { titleDir.relativize(it).invariantSeparatorsPathString }
    }

    private fun hidden(name: String): Boolean =
        name.startsWith('.') || name.startsWith('_') || name.startsWith("~$") || name.lowercase() in leavings

    private fun allowed(path: String): Boolean = path in manifests || roads.any { it.matches(path) }
}

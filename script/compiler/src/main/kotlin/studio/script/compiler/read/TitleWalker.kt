package studio.script.compiler.read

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
        setOf("title.toml", "cast.toml", "rules.toml", "clues.toml", "lexicon.toml", "seeds.toml", "files.toml")
    private val episode = Regex("""seasons/[^/]+/[^/]+\.(?:txt|story|bind\.toml)""")
    private val picture = Regex("""assets/img/e[0-9]+/[^/]+\.webp""")
    private val sound = Regex("""assets/audio/(?:cue|voice/e[0-9]+)/[^/]+\.ogg""")
    private val waveform = Regex("""assets/audio/voice/e[0-9]+/[^/]+\.peaks\.json""")
    private val model = Regex("""assets/model/[^/]+\.glb""")
    private val document = Regex("""assets/doc/[^/]+\.toml""")

    public fun files(titleDir: Path): List<Path> {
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
                    if (dir.parent == titleDir && name != "seasons" &&
                        name != "assets"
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
                        if (allowed(relative)) selected.add(file)
                    }
                    return FileVisitResult.CONTINUE
                }
            },
        )
        return selected.sortedBy { titleDir.relativize(it).invariantSeparatorsPathString }
    }

    private fun hidden(name: String): Boolean = name.startsWith('.') || name.startsWith('_')

    private fun allowed(path: String): Boolean =
        path in manifests || episode.matches(path) || picture.matches(path) ||
            sound.matches(path) || waveform.matches(path) || model.matches(path) || document.matches(path)
}

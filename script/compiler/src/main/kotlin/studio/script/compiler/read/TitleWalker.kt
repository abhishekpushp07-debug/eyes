package studio.script.compiler.read

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

internal object TitleWalker {
    fun files(titleDir: Path): List<Path> {
        val root = titleDir.resolve("seasons")
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        return Files.list(root).use { seasons ->
            seasons
                .filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) }
                .filter { !it.fileName.toString().startsWith(".") && !it.fileName.toString().startsWith("_") }
                .flatMap { Files.list(it) }
                .filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                .filter { sourceFile.matches(it.fileName.toString()) }
                .sorted()
                .toList()
        }
    }

    private val sourceFile = Regex("""[^_.][^/]*\.(txt|story|bind\.toml)""")
}

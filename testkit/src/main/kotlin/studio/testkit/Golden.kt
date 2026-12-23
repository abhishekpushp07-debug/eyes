package studio.testkit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE

/** Gradle test workers start in their own module. Only an explicit update run may replace expectations. */
public object Golden {
    public fun assertText(
        name: String,
        actual: String,
    ): Unit = files().assertText(name, actual)

    public fun assertJson(
        name: String,
        actual: String,
    ): Unit = files().assertJson(name, actual)

    private fun files(): GoldenFiles = GoldenFiles(Path.of(""), System.getProperty("golden.update").toBoolean())
}

internal class GoldenFiles(
    private val module: Path,
    private val update: Boolean,
) {
    fun assertText(
        name: String,
        actual: String,
    ) {
        compare(name, actual.normalized(), null)
    }

    fun assertJson(
        name: String,
        actual: String,
    ) {
        val text = actual.normalized()
        val tree = parse(text)
        if (tree == null) {
            val output = golden(name).actualFile()
            write(output, text)
            throw AssertionError("Invalid JSON for $name. See $output")
        }
        compare(name, text, tree)
    }

    private fun compare(
        name: String,
        actual: String,
        tree: JsonElement?,
    ) {
        val file = golden(name)
        if (update) {
            write(file, actual)
            return
        }
        val expected = if (Files.exists(file, NOFOLLOW_LINKS)) Files.readString(file).normalized() else null
        if (expected != null && matches(expected, actual, tree)) return

        val output = file.actualFile()
        write(output, actual)
        if (expected == null) throw AssertionError("Missing golden $name. See $output")
        throw AssertionError("$name differs at line ${firstDifference(expected, actual)}. See $output")
    }

    private fun matches(
        expected: String,
        actual: String,
        tree: JsonElement?,
    ): Boolean = if (tree == null) expected == actual else parse(expected) == tree

    private fun parse(text: String): JsonElement? =
        try {
            Json.parseToJsonElement(text)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun firstDifference(
        expected: String,
        actual: String,
    ): Int {
        val left = expected.lineSequence().iterator()
        val right = actual.lineSequence().iterator()
        var line = FIRST_LINE
        while (left.hasNext() && right.hasNext() && left.next() == right.next()) line++
        return line
    }

    private fun golden(name: String): Path {
        val path = Path.of(name)
        require(name.isNotBlank() && path.root == null && '\\' !in name) { "Expected a relative golden name" }
        require(path.none { it.toString() in reserved }) { "Unsafe golden path $name" }
        val relative = Path.of("src/test/golden").resolve(path)
        var parent = module.toRealPath()
        for (segment in relative.parent) {
            parent = parent.resolve(segment)
            ensureDirectory(parent)
        }
        val target = parent.resolve(relative.fileName)
        require(!Files.isSymbolicLink(target)) { "Golden must not be a link at $target" }
        return target
    }

    private fun ensureDirectory(directory: Path) {
        if (Files.isDirectory(directory, NOFOLLOW_LINKS)) return
        try {
            Files.createDirectory(directory)
        } catch (_: FileAlreadyExistsException) {
            // Other workers can create the same parent, but a link is never a valid directory here.
            require(Files.isDirectory(directory, NOFOLLOW_LINKS)) { "Unsafe golden directory $directory" }
        }
    }

    private fun write(
        path: Path,
        text: String,
    ) {
        require(!Files.isSymbolicLink(path)) { "Golden output must not be a link at $path" }
        // Replace the directory entry. Truncating in place could also overwrite a hard-linked source file.
        val temp = Files.createTempFile(path.parent, ".golden-", ".tmp")
        try {
            Files.writeString(temp, text, WRITE, NOFOLLOW_LINKS)
            Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun String.normalized(): String = replace("\r\n", "\n").replace('\r', '\n')

    private fun Path.actualFile(): Path = resolveSibling("$fileName.actual")

    private companion object {
        const val FIRST_LINE = 1
        val reserved = setOf(".", "..", "builders")
    }
}

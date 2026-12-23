package studio.testkit

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

public object Fixtures {
    public fun repoRoot(): Path {
        val start = Path.of("").toAbsolutePath().normalize()
        return generateSequence(start) { it.parent }
            .firstOrNull { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
            ?: error("Could not find settings.gradle.kts above $start")
    }

    public fun read(relativePath: String): String {
        val root = repoRoot()
        val file = root.resolve(relativePath).normalize()
        require(!Path.of(relativePath).isAbsolute && file.startsWith(root)) {
            "Fixture must be relative to $root, tried $file"
        }
        return try {
            Files.readString(file, Charsets.UTF_8)
        } catch (failure: IOException) {
            throw IOException("Cannot read fixture $file", failure)
        }
    }
}

package studio.buildcheck

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

private val blockedPackage = Regex("""(?:^|\.)(?:dev|debug|fake)\.""")
private val mappingRow = Regex("""([^\s:]+)\s+->\s+([^\s:]+):""")

/** Inspect selected release roots and the surviving names in the same build's R8 output. */
fun checkReleaseClasses(roots: List<File>, mapping: File) {
    var classes = 0

    fun checkType(name: String) {
        require(!blockedPackage.containsMatchIn(name)) { "Excluded release class $name" }
    }

    fun inspect(path: String) {
        if (!path.endsWith(".class")) return
        checkType(path.removeSuffix(".class").replace('/', '.'))
        classes++
    }

    for (root in roots) {
        if (root.isDirectory) {
            Files.walk(root.toPath()).use { paths ->
                paths.forEach { path ->
                    require(!Files.isSymbolicLink(path)) { "Unresolved release classpath link" }
                    if (Files.isRegularFile(path)) inspect(path.toFile().relativeTo(root).invariantSeparatorsPath)
                }
            }
        } else {
            ZipFile(root).use { jar ->
                for (entry in jar.entries()) if (!entry.isDirectory) inspect(entry.name)
            }
        }
    }
    require(classes > 0) { "Empty release classpath" }

    var mapped = 0
    mapping.useLines { lines ->
        for (line in lines) {
            val row = line.trim()
            if (row.isEmpty() || row.startsWith('#')) continue
            if (line.first().isWhitespace() && !row.endsWith(':')) continue
            val match = requireNotNull(mappingRow.matchEntire(row)) { "Invalid R8 class row" }
            val (original, surviving) = match.destructured
            checkType(original)
            checkType(surviving)
            mapped++
        }
    }
    require(mapped > 0) { "Missing R8 class rows" }
}

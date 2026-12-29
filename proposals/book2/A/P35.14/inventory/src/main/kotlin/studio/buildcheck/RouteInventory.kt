package studio.buildcheck

import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat

data class RouteBuild(val id: String, val variant: String, val r8Invocation: String)
data class RouteFile(val build: RouteBuild, val path: Path, val sha256: String)
data class RouteInput(val origin: String, val jar: RouteFile)

/** Compare the producer's complete, flattened program roots to the inputs observed at R8. */
fun auditReleaseRoutes(
    expected: RouteBuild,
    producer: List<RouteInput>,
    r8Inputs: List<Path>,
    mapping: RouteFile,
    apk: RouteFile,
    bundle: RouteFile,
): Int {
    val roots = producer.toList()
    val observed = r8Inputs.toList()
    val jars = roots.map { it.jar }
    require(expected.variant == "release") { "Expected release variant" }
    for (id in listOf(expected.id, expected.r8Invocation)) {
        require(id.isNotBlank() && id.none { it.isWhitespace() || it.isISOControl() }) { "Invalid build identity" }
    }
    val origins = mutableSetOf<String>()
    for ((origin, jar) in roots) {
        require(origin == origin.trim() && origin.none { it.isISOControl() || it == '\\' })
        require(origin.split('/').all { it.isNotBlank() && it != "." && it != ".." })
        require(origins.add(origin)) { "Repeated program root" }
        require(jar.path.fileName.toString().endsWith(".jar")) { "Expected flattened program JAR" }
    }
    val paths = jars.map { it.path }.toSet()
    require(paths.isNotEmpty() && paths.size == jars.size && paths.size == observed.size && paths == observed.toSet()) {
        "Missing, repeated or unexpected R8 input"
    }
    require(apk.path.fileName.toString().endsWith(".apk") && bundle.path.fileName.toString().endsWith(".aab"))
    val files = jars + listOf(mapping, apk, bundle)
    require(files.all { it.build == expected }) { "Different build, variant or R8 invocation" }
    require(files.map { it.sha256 }.toSet().size == files.size) { "Repeated artifact content" }
    return withStableRouteFiles(files) {
        scanRouteClasses(observed + listOf(apk.path, bundle.path), mapping.path, complete = true)
    }
}

internal fun withStableRouteFiles(files: List<RouteFile>, inspect: () -> Int): Int {
    fun verify() {
        for (file in files) {
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                require(Files.isRegularFile(file.path)) { "Missing release file" }
                DigestInputStream(Files.newInputStream(file.path), digest).use {
                    it.transferTo(OutputStream.nullOutputStream())
                }
            } catch (failure: IOException) {
                throw IllegalArgumentException("Unreadable release file", failure)
            }
            require(HexFormat.of().formatHex(digest.digest()) == file.sha256) { "Release file hash mismatch" }
        }
    }
    verify()
    val count = inspect()
    verify()
    return count
}

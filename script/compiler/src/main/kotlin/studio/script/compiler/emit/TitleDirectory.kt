package studio.script.compiler.emit

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.script.compiler.read.TitleSource
import studio.script.model.CanonicalJson
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE

internal fun writeTitle(
    source: TitleSource,
    out: Path,
    prepared: PreparedTitle,
): Path {
    val id = source.manifest.id.value
    val destination = out.resolve(id)
    Files.createDirectories(out)
    val stage = Files.createTempDirectory(out, ".$id-")
    try {
        val files =
            prepared.files
                .map { (name, bytes) ->
                    val target = stage.resolve(name)
                    Files.createDirectories(target.parent)
                    Files.write(target, bytes)
                    entry(name, bytes)
                }.toMutableList()
        Files.createDirectories(stage.resolve("assets"))
        for (asset in prepared.assets.files.distinctBy { it.sha256 }) {
            val bytes = Files.readAllBytes(source.titleDir.resolve(asset.path))
            val name = "assets/${asset.sha256}"
            if (digest(bytes) != asset.sha256) throw IOException("Asset changed during compilation")
            Files.write(stage.resolve(name), bytes)
            files.add(entry(name, bytes))
        }
        val index =
            buildJsonObject {
                put("title", id)
                put("version", source.manifest.version)
                put("engineApi", source.manifest.engineApi)
                put("files", JsonArray(files.sortedBy { it["path"].toString() }))
            }
        Files.write(stage.resolve("index.json"), CanonicalJson.encode(JsonObject.serializer(), index))
        replace(stage, destination)
        return destination
    } finally {
        removeTree(stage)
    }
}

private fun entry(
    name: String,
    bytes: ByteArray,
): JsonObject =
    buildJsonObject {
        put("path", name)
        put("size", bytes.size)
        put("sha256", digest(bytes))
    }

private fun replace(
    stage: Path,
    destination: Path,
) {
    if (!Files.exists(destination, NOFOLLOW_LINKS)) {
        Files.move(stage, destination, ATOMIC_MOVE)
        return
    }
    val previous = stage.resolveSibling("${stage.fileName}.old")
    Files.move(destination, previous, ATOMIC_MOVE)
    try {
        Files.move(stage, destination, ATOMIC_MOVE)
    } catch (error: IOException) {
        Files.move(previous, destination, ATOMIC_MOVE)
        throw error
    }
    removeTree(previous)
}

private fun removeTree(path: Path) {
    if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
        Files.newDirectoryStream(path).use { children ->
            children.forEach(::removeTree)
        }
    }
    Files.deleteIfExists(path)
}

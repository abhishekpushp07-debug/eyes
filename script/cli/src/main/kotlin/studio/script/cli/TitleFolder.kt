package studio.script.cli

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import studio.kernel.Hash
import studio.script.model.CanonicalJson
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal const val INDEX = "index.json"
internal const val TITLE_PACK = "title.pack"
internal const val CATALOG_DAYS = "catalog.days"
internal const val ASSETS = "assets/"

/** One plain sentence for the person at the keyboard. A command prints it instead of a stack trace. */
internal class Refusal(
    message: String,
) : RuntimeException(message)

internal fun refuse(why: String): Nothing = throw Refusal(why)

/** A folder the compiler has written. Every byte was compared with its index before anything else looks at it. */
internal class TitleFolder(
    val pack: TitlePack,
    val files: Map<String, ByteArray>,
) {
    /** The same index the compiler writes: `PackIndex` on the phone reads it. */
    fun index(): ByteArray {
        val rows =
            files.toSortedMap(compareBy { JsonPrimitive(it).toString() }).map { (path, bytes) ->
                buildJsonObject {
                    put("path", path)
                    put("size", bytes.size)
                    put("sha256", Hash.sha256(bytes).hex)
                }
            }
        val index =
            buildJsonObject {
                put("title", pack.manifest.id.value)
                put("version", pack.manifest.version)
                put("engineApi", pack.manifest.engineApi)
                put("files", JsonArray(rows))
            }
        return CanonicalJson.encode(JsonObject.serializer(), index)
    }

    companion object {
        fun read(root: Path): TitleFolder {
            if (root.any { it.toString().equals("builders", ignoreCase = true) }) refuse("Not a compiled title folder")
            val files =
                try {
                    val index = Json.parseToJsonElement(Files.readString(root.resolve(INDEX))).jsonObject
                    index.getValue("files").jsonArray.associate { row ->
                        val file = row.jsonObject
                        val path = file.getValue("path").jsonPrimitive.content
                        path to file.checked(root, path)
                    }
                } catch (_: NoSuchElementException) {
                    refuse("$INDEX is not an index of a compiled title")
                } catch (_: SerializationException) {
                    refuse("$INDEX is not an index of a compiled title")
                }
            val pack =
                files[TITLE_PACK]?.let { TitlePack.decode(it).getOrNull() } ?: refuse("$TITLE_PACK does not open")
            return TitleFolder(pack, files)
        }

        private fun JsonObject.checked(
            root: Path,
            path: String,
        ): ByteArray {
            val file = root.resolve(path).normalize()
            if (!file.startsWith(root.normalize()) || !Files.isRegularFile(file, NOFOLLOW_LINKS)) {
                refuse("The index names a file that is not there: $path")
            }
            val bytes = Files.readAllBytes(file)
            val same = getValue("size").jsonPrimitive.int == bytes.size
            if (!same || getValue("sha256").jsonPrimitive.content != Hash.sha256(bytes).hex) {
                refuse("A file is not the one the index describes: $path")
            }
            return bytes
        }
    }
}

internal fun writeFiles(
    root: Path,
    files: Map<String, ByteArray>,
) {
    for ((path, bytes) in files) {
        val file = root.resolve(path)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }
}

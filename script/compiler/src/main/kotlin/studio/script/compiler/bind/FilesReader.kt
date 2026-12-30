package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileFolder

internal sealed interface FileGate {
    data object Always : FileGate

    data class Pin(
        val id: PinId,
    ) : FileGate

    data class Point(
        val episode: Int,
        val anchor: String,
    ) : FileGate
}

internal data class FileLink(
    val key: String,
    val value: String,
)

internal data class FileEntry(
    val id: AssetId,
    val details: FileDetails,
    val link: FileLink,
    val gate: FileGate,
    val path: String,
)

internal class FileDeclarations(
    val folders: List<FileFolder>,
    val files: List<FileEntry>,
    private val source: TomlSource,
) {
    val byId = files.associateBy(FileEntry::id)
    val documents = files.filter { it.link.key == "doc" }.mapTo(mutableSetOf()) { it.link.value }

    fun ref(path: String): SourceRef = SourceRef(FILE_NAME, source.line(path))

    /**
     * What Files can show in this [episode] of the [season], today's and what he has had since earlier ones. A photo may be in
     * no message at all, and a pack that named it too soon would give it away. Two files of one picture name it once.
     */
    fun pictures(
        season: SeasonTree,
        episode: Int,
        phones: PhoneCast?,
    ): List<NamedAsset> =
        files
            .filter { it.link.key == "image" && (it.opensIn(season, phones) ?: Int.MAX_VALUE) <= episode }
            .distinctBy { it.link.value }
            .map { NamedAsset(it.link.value, "image", ref("${it.path}.image"), "files") }
}

internal fun TitleSource.fileDeclarations(): Outcome<FileDeclarations?> =
    fileManifest.flatMap { source -> if (source == null) Outcome.Ok(null) else FilesReader(source).read() }

private const val FILE_NAME = "files.toml"

internal class FilesReader(
    private val source: TomlSource,
) {
    private val problems = mutableListOf<Problem>()

    fun read(): Outcome<FileDeclarations> {
        (source.keys - ROOT_KEYS).forEach { problem(ProblemCode.PARSE_KEY_UNKNOWN, it) }
        val folders = folders()
        val known = folders.mapTo(mutableSetOf(), FileFolder::id)
        val files = files()
        val ids = mutableSetOf<AssetId>()
        for (file in files) {
            if (!ids.add(file.id)) problem(ProblemCode.BIND_DUPLICATE_KEY, "${file.path}.id")
            if (file.details.folder !in known) problem(ProblemCode.BIND_FILE_TARGET_MISSING, "${file.path}.folder")
        }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(FileDeclarations(folders, files, source))
    }

    private fun problem(
        code: ProblemCode,
        path: String,
    ) {
        val location = if (path in source.lines) path else path.substringBeforeLast('.')
        problems.add(invalid(SourceRef(FILE_NAME, source.line(location)), "Check the file directory field", code))
    }

    private fun folders(): List<FileFolder> {
        val ids = mutableSetOf<String>()
        return rows("folder").mapNotNull { (path, row) ->
            checkKeys(row, path, FOLDER_KEYS)
            val id = string(row, path, "id") ?: return@mapNotNull null
            val name = string(row, path, "name") ?: return@mapNotNull null
            if (!ids.add(id)) problem(ProblemCode.BIND_DUPLICATE_KEY, "$path.id")
            FileFolder(id, name)
        }
    }

    private fun files(): List<FileEntry> =
        rows("file").mapNotNull { (path, row) ->
            val id = string(row, path, "id") ?: return@mapNotNull null
            val checked = AssetId.of(id).getOrNull() ?: return@mapNotNull invalid("$path.id")
            val details = details(row, path) ?: return@mapNotNull null
            val kind = string(row, path, "kind") ?: return@mapNotNull null
            val key = SOURCE_KEYS[kind] ?: return@mapNotNull invalid("$path.kind")
            checkKeys(row, path, FILE_KEYS + key)
            val value = string(row, path, key) ?: return@mapNotNull null
            val gate = visibility(row, path) ?: return@mapNotNull null
            FileEntry(checked, details, FileLink(key, value), gate, path)
        }

    private fun details(
        row: JsonObject,
        path: String,
    ): FileDetails? {
        val name = string(row, path, "name") ?: return null
        val folder = string(row, path, "folder") ?: return null
        val raw = string(row, path, "date") ?: return null
        val date = StoryDate.parse(raw).getOrNull() ?: return invalid("$path.date")
        return FileDetails(folder, name, date)
    }

    private fun rows(key: String): List<Pair<String, JsonObject>> {
        val raw = source.data[key] ?: return emptyList()
        if (raw !is JsonArray) {
            invalid(key)
            return emptyList()
        }
        return raw.mapIndexedNotNull { index, entry ->
            val path = "$key[$index]"
            if (entry is JsonObject) path to entry else invalid(path)
        }
    }

    private fun checkKeys(
        row: JsonObject,
        path: String,
        allowed: Set<String>,
    ) {
        for (key in row.keys - allowed) problem(ProblemCode.PARSE_KEY_UNKNOWN, "$path.$key")
    }

    private fun string(
        row: JsonObject,
        path: String,
        key: String,
    ): String? {
        if (key !in row) {
            problem(ProblemCode.PARSE_KEY_MISSING, "$path.$key")
            return null
        }
        val field = row[key] as? JsonPrimitive
        if (field == null || !field.isString || field.content.isBlank()) return invalid("$path.$key")
        return field.content
    }

    private fun visibility(
        row: JsonObject,
        path: String,
    ): FileGate? {
        val at = "$path.visibleFrom"
        val rule = row["visibleFrom"]
        if (rule is JsonObject) {
            checkKeys(rule, at, ANCHOR_KEYS)
            val value = rule["episode"] as? JsonPrimitive
            val episode = value?.takeUnless { it.isString }?.intOrNull ?: return invalid("$at.episode")
            if (episode < FIRST_EPISODE) return invalid("$at.episode")
            val anchor = string(rule, at, "anchor") ?: return null
            if (!validAnchor(anchor)) return invalid("$at.anchor")
            return FileGate.Point(episode, anchor)
        }
        val literal = string(row, path, "visibleFrom") ?: return null
        if (literal == "always") return FileGate.Always
        val pin = PinId.of(literal).getOrNull() ?: return invalid(at)
        return FileGate.Pin(pin)
    }

    private fun validAnchor(anchor: String): Boolean =
        when {
            anchor.startsWith("pin(") -> {
                val id = anchor.removePrefix("pin(").removeSuffix(")")
                anchor.endsWith(')') && PinId.of(id).getOrNull() != null
            }

            anchor.startsWith("event(") -> {
                val text = anchor.removePrefix("event(\"").removeSuffix("\")")
                anchor == "event(\"$text\")" && text.isNotBlank()
            }

            else -> {
                true
            }
        }

    private fun invalid(path: String): Nothing? {
        problem(ProblemCode.PARSE_VALUE_INVALID, path)
        return null
    }

    private companion object {
        const val FIRST_EPISODE = 1
        val ROOT_KEYS = setOf("folder", "file")
        val FOLDER_KEYS = setOf("id", "name")
        val FILE_KEYS = setOf("id", "name", "kind", "date", "folder", "visibleFrom")
        val ANCHOR_KEYS = setOf("episode", "anchor")
        val SOURCE_KEYS = mapOf("document" to "doc", "log" to "log", "old-chat" to "thread", "image" to "image")
    }
}

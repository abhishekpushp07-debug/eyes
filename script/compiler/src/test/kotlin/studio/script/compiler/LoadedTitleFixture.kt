package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import java.nio.file.Files
import java.nio.file.Path

/** Only the compiler understands TOML. The model suite consumes a typed JSON fixture. */
internal fun main(args: Array<String>) {
    val title = Path.of(args.first())
    val output = Path.of(args.last())
    val loaded = ManifestReader.read(title).flatMap(ManifestRules::validate)
    check(loaded.problemsOrEmpty().isEmpty()) { "Expected a valid reference title" }
    val source = checkNotNull(loaded.getOrNull())
    val json = Json { encodeDefaults = true }
    val tree =
        buildJsonObject {
            put("manifest", json.encodeToJsonElement(source.manifest))
            put("cast", json.encodeToJsonElement(source.cast))
        }
    Files.createDirectories(output.parent)
    Files.writeString(output, tree.toString())
}

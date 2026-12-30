package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.read.TomlSource
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path

/** Every title there is, games and fixtures. */
internal fun titleFolders(): List<Path> =
    listOf("titles", "titles/_fixtures")
        .flatMap { parent -> Files.newDirectoryStream(Fixtures.repoRoot().resolve(parent)).use { it.toList() } }
        .filter { Files.isRegularFile(it.resolve("title.toml")) }
        .sorted()

internal fun bindingFiles(): List<Path> =
    titleFolders().flatMap(TitleWalker::files).filter { it.toString().endsWith(".bind.toml") }

/** What a binding file says. */
internal fun dataOf(text: String): JsonObject = checkNotNull(TomlSource.parse("bind.toml", text).getOrNull()).data

/** The rows of a file by the names the problems give them, from the top down. */
internal fun rowsOf(
    data: JsonObject,
    name: String = "",
): List<Pair<String, JsonObject>> =
    listOf(name to data) +
        data.flatMap { (key, value) ->
            (value as? JsonArray).orEmpty().flatMapIndexed { index, row ->
                val path = if (name.isEmpty()) "$key[$index]" else "$name.$key[$index]"
                (row as? JsonObject)?.let { rowsOf(it, path) }.orEmpty()
            }
        }

package studio.script.compiler.read

import java.nio.file.Path
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome

internal class TomlSource(val data: JsonObject, val lines: Map<String, Int>) {
    fun line(key: String) = lines[key] ?: 1

    companion object {
        lateinit var input: TomlSource
        fun read(path: Path): Outcome<TomlSource> {
            check(path.fileName.toString() == "paper.toml")
            return Outcome.Ok(input)
        }
    }
}

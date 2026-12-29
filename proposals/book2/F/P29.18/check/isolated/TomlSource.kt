package studio.script.compiler.read

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import java.nio.file.Path
import java.util.Base64

/** Test adapter for syntactically valid synthetic TOML only. Fail the harness on unsupported input. */
internal class TomlSource(val data: JsonObject) {
    companion object {
        private val decode = """
            import base64, sys, tomllib
            def emit(item):
                if isinstance(item, dict):
                    print("o", len(item))
                    for key, value in item.items():
                        emit(key)
                        emit(value)
                elif isinstance(item, list):
                    print("a", len(item))
                    for value in item:
                        emit(value)
                elif isinstance(item, (str, int, float, bool)):
                    print("s" if isinstance(item, str) else "n", base64.b64encode(str(item).encode()).decode())
                else:
                    raise ValueError("unsupported test value")
            with open(sys.argv[1], "rb") as source:
                emit(tomllib.load(source))
        """.trimIndent()

        fun read(path: Path): Outcome<TomlSource> {
            val process = ProcessBuilder("python3", "-I", "-c", decode, path.toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start()
            val lines = process.inputStream.bufferedReader().use { it.readLines() }.iterator()
            check(process.waitFor() == 0)
            fun item(): JsonElement {
                val line = lines.next()
                val value = line.substringAfter(' ')
                return when (line.first()) {
                    'o' -> JsonObject(buildMap {
                        repeat(value.toInt()) { put((item() as JsonPrimitive).content, item()) }
                    })
                    'a' -> JsonArray(List(value.toInt()) { item() })
                    's', 'n' -> JsonPrimitive(Base64.getDecoder().decode(value).decodeToString(), line.first() == 's')
                    else -> error("Bad fixture")
                }
            }
            val data = item() as JsonObject
            check(!lines.hasNext())
            return Outcome.Ok(TomlSource(data))
        }
    }
}

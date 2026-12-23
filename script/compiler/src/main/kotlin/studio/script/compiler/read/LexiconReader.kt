package studio.script.compiler.read

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Lexicon
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ValidationScope
import studio.kernel.validate
import studio.script.model.Lexicons
import java.nio.file.Path

/** Accept both quoted literal keys and TOML paths such as [chat] followed by typing = "...". */
public object LexiconReader {
    private const val FILE = "lexicon.toml"

    public fun read(titleDir: Path): Outcome<Lexicon> {
        val file =
            TitleWalker.files(titleDir).firstOrNull { it == titleDir.resolve(FILE) }
                ?: return Outcome.Ok(Lexicons.defaults)
        return TomlSource.read(file).flatMap { source ->
            val entries = linkedMapOf<String, String>()
            validate { collect(source, source.data, "", entries) }.flatMap {
                val checked = Lexicons.layered(entries) { key -> SourceRef(FILE, source.line(key)) }
                Outcome.Ok(checked.value, checked.warnings)
            }
        }
    }

    private fun ValidationScope.collect(
        source: TomlSource,
        table: JsonObject,
        prefix: String,
        entries: MutableMap<String, String>,
    ) {
        for ((name, value) in table) {
            val key = prefix + name
            val ref = SourceRef(FILE, source.line(key))
            when {
                value is JsonObject -> {
                    collect(source, value, "$key.", entries)
                }

                value !is JsonPrimitive || !value.isString -> {
                    check(false, ProblemCode.PARSE_VALUE_INVALID, ref) { "Expected a string for '$key'" }
                }

                key in entries -> {
                    check(false, ProblemCode.BIND_DUPLICATE_KEY, ref) { "Duplicate lexicon key '$key'" }
                }

                else -> {
                    entries[key] = value.content
                }
            }
        }
    }
}

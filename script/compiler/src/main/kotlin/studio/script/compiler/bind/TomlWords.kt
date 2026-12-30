package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val BARE = Regex("[A-Za-z0-9_-]+")
private const val HEX = 16
private const val DIGITS = 4

/** The value as a person types it. Quotes stay the kind they are in [like], the words that stood there before. */
internal fun JsonElement.toml(like: String = ""): String =
    when (this) {
        is JsonPrimitive -> {
            if (isString) content.quoted(like.firstOrNull { it in "\"'" } == '\'') else content
        }

        is JsonArray -> {
            joinToString(", ", "[", "]") { it.toml(like) }
        }

        is JsonObject -> {
            if (isEmpty()) {
                "{}"
            } else {
                entries.joinToString(
                    ", ",
                    "{ ",
                    " }",
                ) { (key, value) -> value.cell(key) }
            }
        }
    }

internal fun JsonElement.cell(
    key: String,
    equals: String = " = ",
): String = key.bare() + equals + toml()

internal fun String.bare(): String = if (BARE.matches(this)) this else quoted(false)

/** Single quotes take words as they are, so words with double quotes of their own go into them. */
private fun String.quoted(single: Boolean): String {
    val plain = none { it == '\'' || it.isISOControl() }
    if (plain && (single || '"' in this || '\\' in this)) return "'$this'"
    return map(::escaped).joinToString("", "\"", "\"")
}

private fun escaped(char: Char): String =
    when {
        char == '"' || char == '\\' -> "\\$char"
        char == '\n' -> "\\n"
        char == '\t' -> "\\t"
        char.isISOControl() -> "\\u" + char.code.toString(HEX).padStart(DIGITS, '0')
        else -> char.toString()
    }

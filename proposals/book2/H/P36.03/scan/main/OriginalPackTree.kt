package studio.script.compiler.report

/** Input is the bounded, inflated payload of a checked pack. Never re-encode a typed pack here. */
internal fun originalPackTree(bytes: ByteArray): Map<String, Any?> =
    try {
        PackJson(bytes.decodeToString(throwOnInvalidSequence = true)).read()
    } catch (_: java.nio.charset.CharacterCodingException) {
        throw IllegalArgumentException("Invalid pack encoding")
    }

// A JsonObject already lost earlier members with the same decoded name.
// Read once, checking each name before inserting it, including inside unknown objects.
private class PackJson(private val text: String) {
    private var at = 0
    private fun peek() = text.getOrNull(at)
    private fun take(c: Char): Boolean {
        if (peek() != c) return false
        at++
        return true
    }

    private fun space() {
        while (at < text.length && text[at] in " \r\t\n") at++
    }

    fun read(): Map<String, Any?> {
        space()
        val result = fields(1)
        space()
        require(at == text.length)
        return result
    }

    private fun fields(depth: Int): Map<String, Any?> {
        require(take('{'))
        space()
        val result = linkedMapOf<String, Any?>()
        if (!take('}')) {
            do {
                space()
                val key = string()
                require(key !in result)
                space()
                require(take(':'))
                result[key] = value(depth)
                space()
            } while (take(','))
            require(take('}'))
        }
        return result
    }

    private fun value(depth: Int): Any? {
        space()
        require(depth <= 128)
        return when (peek()) {
            '{' -> fields(depth + 1)
            '[' -> {
                at++
                space()
                val items = mutableListOf<Any?>()
                if (!take(']')) {
                    do {
                        items.add(value(depth + 1))
                        space()
                    } while (take(','))
                    require(take(']'))
                }
                items
            }
            '"' -> string()
            else -> {
                val start = at
                while (at < text.length && text[at] !in ",]} \r\t\n") at++
                when (val token = text.substring(start, at)) {
                    "null" -> null
                    "true" -> true
                    "false" -> false
                    else -> {
                        require(number.matches(token))
                        token.toIntOrNull() ?: NumberToken(token)
                    }
                }
            }
        }
    }

    private fun string(): String = buildString {
        require(take('"'))
        while (!take('"')) {
            require(at < text.length)
            val c = text[at++]
            require(c >= ' ')
            if (c != '\\') append(c) else {
                require(at < text.length)
                append(when (val escape = text[at++]) {
                    '"', '\\', '/' -> escape
                    'b' -> '\b'
                    'f' -> '\u000c'
                    'n' -> '\n'
                    'r' -> '\r'
                    't' -> '\t'
                    'u' -> {
                        var code = 0
                        repeat(4) {
                            require(at < text.length && text[at] in "0123456789abcdefABCDEF")
                            code = 16 * code + text[at++].digitToInt(16)
                        }
                        code.toChar()
                    }
                    else -> throw IllegalArgumentException()
                })
            }
        }
        for (i in indices) {
            if (this[i].isHighSurrogate()) require(getOrNull(i + 1)?.isLowSurrogate() == true)
            if (this[i].isLowSurrogate()) require(getOrNull(i - 1)?.isHighSurrogate() == true)
        }
    }

    // Preserve non-Int tokens without letting them stand in for a typed Int or String.
    private data class NumberToken(val spelling: String)
    private val number = Regex("-?(0|[1-9][0-9]*)([.][0-9]+)?([eE][+-]?[0-9]+)?")
}

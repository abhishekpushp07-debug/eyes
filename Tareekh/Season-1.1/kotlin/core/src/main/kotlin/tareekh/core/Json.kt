package tareekh.core

/** A small JSON reader and writer, so the core needs no library. Objects keep their order. Numbers are Double. */
object Json {
    class Bad(message: String) : Exception(message)

    fun read(text: String): Any? {
        val r = Reader(text)
        val x = r.value()
        r.space()
        if (r.at != text.length) throw Bad("Text after the end at ${r.at}")
        return x
    }

    @Suppress("UNCHECKED_CAST")
    fun map(text: String): Map<String, Any?> = read(text) as? Map<String, Any?> ?: throw Bad("Not an object")

    private class Reader(val s: String) {
        var at = 0
        fun space() { while (at < s.length && s[at] <= ' ') at++ }
        fun fail(what: String): Nothing = throw Bad("$what at $at")
        fun value(): Any? {
            space()
            if (at >= s.length) fail("Nothing here")
            return when (s[at]) {
                '{' -> obj()
                '[' -> list()
                '"' -> string()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> number()
            }
        }
        fun word(w: String, x: Any?): Any? { if (!s.startsWith(w, at)) fail("Not $w"); at += w.length; return x }
        fun number(): Double {
            val from = at
            while (at < s.length && (s[at].isDigit() || s[at] in "+-.eE")) at++
            return s.substring(from, at).toDoubleOrNull() ?: fail("Not a number")
        }
        fun string(): String {
            at++
            val from = at
            while (at < s.length && s[at] != '"' && s[at] != '\\') at++
            if (at < s.length && s[at] == '"') return s.substring(from, at++)
            val b = StringBuilder(s.substring(from, at))
            while (true) {
                if (at >= s.length) fail("Text with no end")
                val c = s[at++]
                if (c == '"') return b.toString()
                if (c != '\\') { b.append(c); continue }
                when (val e = s.getOrElse(at++) { fail("Text with no end") }) {
                    'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r'); 'b' -> b.append('\b'); 'f' -> b.append('\u000C')
                    'u' -> { if (at + 4 > s.length) fail("Short \\u"); b.append((s.substring(at, at + 4).toIntOrNull(16) ?: fail("Bad \\u")).toChar()); at += 4 }
                    '"', '\\', '/' -> b.append(e)
                    else -> fail("Unknown \\$e")
                }
            }
        }
        fun list(): List<Any?> {
            at++
            val out = ArrayList<Any?>()
            space()
            if (s.getOrNull(at) == ']') { at++; return out }
            while (true) {
                out += value()
                space()
                when (s.getOrNull(at++)) { ',' -> {} ; ']' -> return out; else -> fail("List with no end") }
            }
        }
        fun obj(): Map<String, Any?> {
            at++
            val out = LinkedHashMap<String, Any?>()
            space()
            if (s.getOrNull(at) == '}') { at++; return out }
            while (true) {
                space()
                if (s.getOrNull(at) != '"') fail("Key expected")
                val k = string()
                space()
                if (s.getOrNull(at++) != ':') fail("Colon expected")
                out[k] = value()
                space()
                when (s.getOrNull(at++)) { ',' -> {} ; '}' -> return out; else -> fail("Object with no end") }
            }
        }
    }

    fun write(x: Any?): String = StringBuilder().also { put(it, x) }.toString()

    private fun put(b: StringBuilder, x: Any?) {
        when (x) {
            null -> b.append("null")
            is Boolean -> b.append(x)
            is Number -> { val d = x.toDouble(); if (d == Math.floor(d) && Math.abs(d) < 1e15) b.append(d.toLong()) else b.append(d) }
            is Map<*, *> -> { b.append('{'); var first = true; for ((k, v) in x) { if (!first) b.append(','); first = false; text(b, k.toString()); b.append(':'); put(b, v) }; b.append('}') }
            is Iterable<*> -> { b.append('['); var first = true; for (v in x) { if (!first) b.append(','); first = false; put(b, v) }; b.append(']') }
            else -> text(b, x.toString())
        }
    }

    private fun text(b: StringBuilder, s: String) {
        b.append('"')
        for (c in s) when {
            c == '"' -> b.append("\\\"")
            c == '\\' -> b.append("\\\\")
            c == '\n' -> b.append("\\n")
            c < ' ' -> b.append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> b.append(c)
        }
        b.append('"')
    }
}

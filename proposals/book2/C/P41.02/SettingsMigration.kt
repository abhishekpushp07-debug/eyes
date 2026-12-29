package studio.platform.settings

// Synthetic line format. ISO-8859-1 is a reversible byte mapping, also for opaque future rows.
internal class SettingsDocument private constructor(val text: String, private val rows: Map<String, IntRange>) {
    operator fun get(key: String): String? = rows[key]?.let { text.substring(it) }

    fun with(key: String, value: String): SettingsDocument {
        val range = rows[key]
        // Prepend new rows so even a final opaque row without a terminator stays untouched.
        return open(if (range == null) "$key=$value\n$text" else text.replaceRange(range, value))
    }

    fun without(key: String): SettingsDocument {
        val value = rows.getValue(key)
        val start = value.first - key.length - 1
        val newline = text.indexOf('\n', value.first)
        return open(text.removeRange(start, if (newline < 0) text.length else newline + 1))
    }

    companion object {
        private val settings = listOf(
            Captions, ReduceMotion, BoldText, HighContrast, TwoPress, TextScale,
            LineSpacing, PlainBubbles, AlwaysShowTime, ReadingPace, ClockTiming
        ).associateBy { it.key }

        fun open(text: String): SettingsDocument {
            val rows = linkedMapOf<String, IntRange>()
            var start = 0
            for (line in text.split('\n')) {
                val key = line.removeSuffix("\r").substringBefore('=')
                val setting = settings[key.substringAfterLast('/')]
                val local = setting?.scope == Scope.PerTitle && titlePattern.matches(key.substringBeforeLast('/'))
                if (key == "schema" || key in settings || local) {
                    require('=' in line && key !in rows) { "Malformed or duplicate setting" }
                    val end = start + line.removeSuffix("\r").length
                    rows[key] = start + key.length + 1 until end
                }
                start += line.length + 1
            }
            val doc = SettingsDocument(text, rows)
            val version = doc["schema"]
            require(version == "1" || version == "2") { "Missing or unsupported settings schema" }
            val next = if (version == "1") StringBuilder(text) else null
            // Reverse order keeps each original value range valid while shorter replacements are applied.
            for ((key, range) in rows.entries.reversed()) {
                val setting = settings[key.substringAfterLast('/')]
                val raw = text.substring(range)
                val replacement = when {
                    key == "schema" -> "2"
                    version == "1" && setting is Preference -> when (raw) {
                        "true" -> Follow.On.name
                        "false" -> Follow.Off.name
                        else -> throw IllegalArgumentException("Invalid legacy setting")
                    }
                    else -> raw.also { require(setting?.parse(it) != null) { "Invalid setting" } }
                }
                next?.replace(range.first, range.last + 1, replacement)
            }
            return if (next == null) doc else open(next.toString())
        }
    }
}

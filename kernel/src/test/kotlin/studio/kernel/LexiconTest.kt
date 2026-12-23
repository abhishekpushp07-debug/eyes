package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals

class LexiconTest {
    @Test
    fun layersAreSnapshotsAndOverridesWin() {
        val input = mutableMapOf("typing" to "Typing", "sent" to "Sent")
        val base = Lexicon(input)
        input.clear()
        val translations = mutableMapOf("typing" to "Escribiendo", "read" to "Leído")
        val overrides = Lexicon(translations)
        translations["typing"] = "Changed"
        val result = Lexicon.layered(base, overrides)
        assertEquals("Typing", base.text("typing"))
        assertEquals("Escribiendo", result.text("typing"))
        assertEquals("Sent", result.text("sent"))
        assertEquals("Leído", result.text("read"))
        assertEquals("Typing", Lexicon.layered(overrides, base).text("typing"))
    }

    @Test
    fun onlySuppliedPlaceholdersAreReplaced() {
        val words = Lexicon(mapOf("chat.typing" to "{name} is typing", "pair" to "{a}: {b} / {a}"))
        assertEquals("Jo is typing", words.text("chat.typing", "name" to "Jo"))
        assertEquals("{a}: {b} / {a}", words.text("pair"))
        assertEquals("Jo: {b} / Jo", words.text("pair", "a" to "Jo"))
        assertEquals("Jo: Yu / Jo", words.text("pair", "b" to "Yu", "a" to "Jo"))
    }

    @Test
    fun replacementsAreLiteralAndNeverRecursive() {
        val words = Lexicon(mapOf("key" to "{a} {b}"))
        val literal = "{b} \\ \$1"
        assertEquals("$literal ok", words.text("key", "a" to "old", "a" to literal, "b" to "ok"))
    }

    @Test
    fun missingKeysWarnOnceWithoutSendingTheirContentsToTheSink() {
        val oldLevel = Log.minLevel
        val oldSink = Log.sink
        val records = mutableListOf<Triple<Level, String, String>>()
        try {
            Log.minLevel = Level.WARN
            Log.sink = { level, tag, message -> records.add(Triple(level, tag, message)) }
            val words = Lexicon(emptyMap())
            assertEquals("<key>", words.text("key"))
            assertEquals("<key>", words.text("key"))
            assertEquals("<unknown>", words.text("unknown"))
            val warning = Triple(Level.WARN, "Lexicon", "LEXICON_MISSING_KEY")
            assertEquals(listOf(warning, warning), records)
        } finally {
            Log.sink = oldSink
            Log.minLevel = oldLevel
        }
    }
}

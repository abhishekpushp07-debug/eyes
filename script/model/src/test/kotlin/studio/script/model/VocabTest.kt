package studio.script.model

import kotlinx.serialization.json.Json
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

internal class VocabTest {
    @Test
    fun realClockPromptRequiresTheExactDelimiter() {
        val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures/golden").toFile()
        val table =
            fixtures
                .listFiles()
                .orEmpty()
                .map { it.resolve("choices.tsv") }
                .first { it.isFile }
        val prompt = table.readLines().first { "own info again." in it }.substringAfterLast('\t')
        val keyword = prompt.substringBefore(" · ")
        val vocab = Vocab(tools = mapOf(keyword to "clock"))
        assertEquals("clock", vocab.toolFor(prompt))
        assertNull(vocab.toolFor("No tool here"))
        assertNull(vocab.toolFor("$keyword· Missing space"))
        assertNull(vocab.toolFor("$keyword ·Missing space"))
        assertNull(vocab.toolFor("Extra $keyword · Wrong position"))
        assertNull(vocab.toolFor(keyword))
    }

    @Test
    fun customSurfacesRoundTripWithoutMutableAliases() {
        val tools = mutableMapOf("PATH" to "map")
        val replies = mutableSetOf("Respond")
        val vocab = Vocab(tools = tools, replyPrompts = replies)
        tools.clear()
        replies.clear()
        val decoded = Json.decodeFromString(Vocab.serializer(), Json.encodeToString(Vocab.serializer(), vocab))
        assertEquals(vocab, decoded)
        assertEquals("map", decoded.toolFor("PATH · Follow clues"))
        assertEquals(setOf("Respond"), decoded.replyPrompts)
    }

    @Test
    fun usualCallPrefixLeavesNoTraceInTheBytes() {
        val usual = CanonicalJson.encode(Vocab.serializer(), Vocab()).decodeToString()
        assertFalse("callPrefix" in usual)
        assertEquals("CALL", Json.decodeFromString(Vocab.serializer(), usual).callPrefix)
    }

    @Test
    fun quotedSpeechIsWrittenOnlyByATitleThatChoosesIt() {
        val chosen = Json.encodeToString(Vocab.serializer(), Vocab(quotedSpeech = true))
        assertEquals(true, Json.decodeFromString(Vocab.serializer(), chosen).quotedSpeech)
        val every = Json { encodeDefaults = true }
        assertEquals(false, "quotedSpeech" in every.encodeToString(Vocab.serializer(), Vocab()))
        assertEquals(false, Json.decodeFromString(Vocab.serializer(), "{}").quotedSpeech)
    }
}

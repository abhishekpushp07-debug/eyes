package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.script.compiler.bind.ClipLineKind
import studio.script.compiler.bind.words

class ClipWordsTest {
    private val speech = "0\tS\tX\r\n10\t[beep]\r\n12\tS\tX\r\n"
    private val seen = "0\tA\n999\tB"
    private fun read(text: String? = speech, description: String? = seen, release: Boolean = true,
                     spoken: Boolean = true) =
        sampleClip.copy(spoken = spoken).words(1000, text, description, release) { lines ->
            lines.indices.map { "k$it" }
        }

    @Test fun allRowsGetKeysIncludingRepeatedTextAndSound() {
        val result = read()
        assertNull(result.error)
        assertTrue(result.owed.isEmpty())
        assertEquals(listOf("k0", "k1", "k2", "k3", "k4"), result.rows.map { it.key })
        assertEquals(listOf("X", "[beep]", "X", "A", "B"), result.rows.map { it.line.source })
        assertEquals(listOf("S", null, "S", null, null), result.rows.map { it.line.speaker })
        assertEquals(ClipLineKind.SOUND, result.rows[1].line.kind)
        assertEquals(ClipLineKind.SEEN, result.rows[3].line.kind)
    }

    @Test fun releaseRefusesMissingSpeechAndDevelopmentListsBothDebts() {
        for (missing in listOf(null, "", "  ", "0\t[beep]")) {
            assertEquals("CLIP_WORDS_MISSING", read(missing).error)
        }
        val dev = read(null, null, release = false)
        assertNull(dev.error)
        assertEquals(listOf("clips/c.words.txt", "clips/c.seen.txt"), dev.owed)
        assertTrue(dev.rows.isEmpty())
        assertEquals("CLIP_SEEN_MISSING", read(description = null).error)
    }

    @Test fun orderIsStrictAndIndependentForEachFile() {
        assertEquals("CLIP_WORDS_ORDER", read("1\tS\tX\n0\t[beep]").error)
        assertEquals("CLIP_WORDS_ORDER", read(description = "2\tA\n2\tB").error)
        assertEquals("BIND_CLIP_TIME", read(description = "1000\tB").error)
        assertEquals("BIND_CLIP_TIME", read("1000\tS\tX").error)
    }

    @Test fun noSpeechAllowsSoundAndStillRequiresDescriptions() {
        assertNull(read(null, spoken = false).error)
        assertNull(read("100\t[beep]", spoken = false).error)
        assertEquals("CLIP_SEEN_MISSING", read(null, null, spoken = false).error)
        assertEquals("CLIP_WORDS_FORMAT", read(spoken = false).error)
    }

    @Test fun filmLengthNeverWidensTheClipWindow() {
        for (ms in listOf(90_000L, 90_001L, 120_000L, 120_001L)) {
            val result = sampleClip.words(ms, "89999\tS\tX", "89999\tY", true) { listOf("x", "y") }
            assertEquals(if (ms == 90_000L) null else "BIND_CLIP_TIME", result.error)
        }
    }

    @Test fun malformedRowsNeverReachTheKeyAllocator() {
        for (bad in listOf("x", "0\t[ ]", "12\t\tX", "0\tS\t", "1\tX", "9".repeat(40) + "\tS\tX")) {
            val result = sampleClip.words(1000, bad, seen, true) { error("Unexpected key allocation") }
            assertEquals("CLIP_WORDS_FORMAT", result.error)
        }
    }

    @Test fun missingBlankOrReusedKeysRefuseEmission() {
        for (bad in listOf(emptyList(), List(5) { "" }, List(5) { "same" })) {
            val result = sampleClip.words(1000, speech, seen, true) { bad }
            assertEquals("CLIP_TEXT_KEY", result.error)
            assertTrue(result.rows.isEmpty())
        }
    }
}

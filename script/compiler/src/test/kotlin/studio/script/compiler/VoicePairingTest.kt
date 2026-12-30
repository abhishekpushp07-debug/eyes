package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.VoicePairing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class VoicePairingTest {
    @Test
    fun attachesThreeRealTranscriptsAndRemovesTheirTimelineMessages() {
        var pairedCount = NO_PAIRS
        for (episode in AstFixture.load().episodes) {
            val original = episode.items.filterIsInstance<Item.Message>()
            val result = VoicePairing.pair(episode, MediaTags.extract(episode).value)
            assertEquals(emptyList(), result.warnings)
            val remaining =
                result.value.episode.items
                    .filterIsInstance<Item.Message>()

            val voices =
                result.value.media.flatMap { (ref, message) ->
                    message.media.filterIsInstance<Media.Voice>().map { ref to it }
                }
            assertEquals(voices.size, original.size - remaining.size)
            for ((ref, voice) in voices) {
                val transcript = original[original.indexOfFirst { it.ref == ref }.inc()]
                assertEquals(transcript.text.trimEnd().removeSurrounding("\""), voice.transcript)
                assertFalse(remaining.any { it.ref == transcript.ref })
            }
            pairedCount += voices.size
        }
        assertEquals(EXPECTED_VOICES, pairedCount)
    }

    @Test
    fun warnsWhenTheFollowingMessageIsNotTheSameSpeaker() {
        val episode =
            assertNotNull(
                AstFixture
                    .parse(
                        """
                        = EP 1 | Practice | 1 Jan 2028 | Short practice
                        09:00 ME: [voice note, 0.25]
                        # A note between messages
                        09:00 Guest: "Different speaker."
                        09:00 ME: "A later message."
                        """.trimIndent(),
                    ).getOrNull(),
            )
        val result = VoicePairing.pair(episode, MediaTags.extract(episode).value)
        val voice = episode.items.filterIsInstance<Item.Message>().first()
        assertEquals(episode.items, result.value.episode.items)
        assertEquals(ProblemCode.SEMANTIC_VOICE_NO_TRANSCRIPT, result.warnings.single().code)
        assertEquals(voice.ref, result.warnings.single().ref)
    }

    @Test
    fun aTranscriptInBentQuotesBelongsToItsNoteToo() {
        val lines =
            "= EP 1 | Practice | 1 Jan 2028 | Short practice\n09:00 ME: [voice note, 0.25]\n" +
                "09:00 ME: “A later message.”"
        val episode = assertNotNull(AstFixture.parse(lines).getOrNull())
        val result = VoicePairing.pair(episode, MediaTags.extract(episode).value)
        val voice =
            result.value.media.values
                .single()
                .media
                .single() as Media.Voice
        assertEquals("A later message.", voice.transcript)
    }

    private companion object {
        const val NO_PAIRS = 0
        const val EXPECTED_VOICES = 3
    }
}

package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaTags
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class MediaTagsTest {
    @Test
    fun matchesTheMediaInventoryAndPreservesTheForwardedCaption() {
        val episodes = AstFixture.load().episodes
        val rows = mutableListOf<List<String>>()
        val durations = mutableListOf<Int>()
        for (episode in episodes) record(episode, rows, durations)
        val expected =
            Files
                .readAllLines(Fixtures.repoRoot().resolve("titles/_fixtures/golden/tareekh/media.tsv"))
                .drop(HEADER_ROWS)
                .map { it.split('\t').take(FIELDS) }
        assertEquals(expected, rows)
        assertEquals(VOICE_SECONDS, durations)
    }

    @Test
    fun readsMediaFormsAndPreservesOrdinaryAndUnknownBrackets() {
        val content = "[2 photos] [screenshots] [2 scans] [video loop stage] [location pin] [audio] [ordinary]"
        val result =
            MediaTags.extract(
                Item.Message("09:00", "ME", content, true, SourceRef("fixture.story", MEDIA_LINE)),
            )

        assertEquals("[audio] [ordinary]", result.value.caption)
        assertEquals(
            listOf(
                Media.Photo(PAIR),
                Media.Screenshot(SINGLE),
                Media.Scan(PAIR),
                Media.VideoLoop("stage"),
                Media.LocationPin,
            ),
            result.value.media,
        )
        assertEquals(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN, result.warnings.single().code)
        assertContains(result.warnings.single().message, "voice note")
    }

    private fun record(
        episode: EpisodeAst,
        rows: MutableList<List<String>>,
        durations: MutableList<Int>,
    ) {
        val extracted = MediaTags.extract(episode)
        assertEquals(emptyList(), extracted.warnings)
        for (item in episode.items.filterIsInstance<Item.Message>()) {
            val message = extracted.value.getValue(item.ref)
            for (tag in message.media) {
                rows.add(listOf(episode.number.toString(), item.ref.line.toString(), item.who, kind(tag)))
                if (tag is Media.Voice) durations.add(tag.seconds)
            }
            if (episode.number == FIRST_EPISODE && Media.ForwardedLabel in message.media) {
                assertEquals(item.text.removePrefix("[forwarded]").trim(), message.caption)
            }
        }
    }

    private fun kind(media: Media): String =
        when (media) {
            is Media.Photo -> "photo"
            is Media.Screenshot -> "screenshot"
            is Media.Scan -> "scan"
            is Media.VideoLoop -> "loop"
            Media.LocationPin -> "pin"
            is Media.Voice -> "voice"
            is Media.ForwardBundle -> "forward.bundle"
            Media.ForwardedLabel -> "forward.label"
        }

    private companion object {
        const val FIRST_EPISODE = 1
        const val FIELDS = 4
        const val HEADER_ROWS = 1
        const val MEDIA_LINE = 2
        const val SINGLE = 1
        const val PAIR = 2
        const val SHORT_VOICE_SECONDS = 38
        const val MEDIUM_VOICE_SECONDS = 72
        const val LONG_VOICE_SECONDS = 130
        val VOICE_SECONDS = listOf(SHORT_VOICE_SECONDS, MEDIUM_VOICE_SECONDS, LONG_VOICE_SECONDS)
    }
}

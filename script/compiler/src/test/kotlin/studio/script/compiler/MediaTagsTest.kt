package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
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
        for (episode in episodes) {
            val extracted = MediaTags.extract(episode)
            assertEquals(emptyList(), extracted.warnings)
            for (item in episode.items.filterIsInstance<Item.Message>()) {
                val message = extracted.value.getValue(item.ref)
                for (tag in message.media) {
                    rows.add(listOf(episode.number.toString(), item.ref.line.toString(), item.who, kind(tag)))
                    if (tag is Media.Voice) durations.add(tag.seconds)
                }
                if (episode.number == 1 && Media.ForwardedLabel in message.media) {
                    assertEquals(item.text.removePrefix("[forwarded]").trim(), message.caption)
                }
            }
        }
        val expected =
            Files
                .readAllLines(Fixtures.repoRoot().resolve("titles/_fixtures/golden/tareekh/media.tsv"))
                .drop(1)
                .map { it.split('\t').take(4) }
        assertEquals(expected, rows)
        assertEquals(listOf(38, 72, 130), durations)
    }

    @Test
    fun readsMediaFormsAndPreservesOrdinaryAndUnknownBrackets() {
        val content = "[2 photos] [screenshots] [2 scans] [video loop stage] [location pin] [audio] [ordinary]"
        val result = MediaTags.extract(Item.Message("09:00", "ME", content, true, SourceRef("fixture.story", 2)))

        assertEquals("[audio] [ordinary]", result.value.caption)
        assertEquals(
            listOf(Media.Photo(2), Media.Screenshot(1), Media.Scan(2), Media.VideoLoop("stage"), Media.LocationPin),
            result.value.media,
        )
        assertEquals(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN, result.warnings.single().code)
        assertContains(result.warnings.single().message, "voice note")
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
}

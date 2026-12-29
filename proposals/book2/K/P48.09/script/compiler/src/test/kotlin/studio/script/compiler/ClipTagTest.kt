package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.query.ClipPreview
import studio.engine.query.MediaPreview
import studio.engine.query.MediaPreviews
import studio.engine.query.PreviewMedia
import studio.kernel.Lexicon
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.ClipTag
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.clipBodyOrNull
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.clipPackMinor

class ClipTagTest {
    private fun extract(text: String) = MediaTags.extract(Item.Message(text))
    private fun clip(text: String): Body.Media {
        val result = extract(text)
        assertTrue(result.warnings.isEmpty())
        return checkNotNull(result.value.clipBodyOrNull())
    }

    @Test fun secondsAndLiteralCaption() {
        val caption = "A  [x]  नमस्ते {duration}."
        assertEquals(Body.Media("clip", seconds = 42, caption = caption), clip("[video, 0.42]  $caption"))
        assertEquals(Body.Media("clip", seconds = 1), clip("[video, 0.01]"))
    }

    @Test fun everyWholeSecondUsesMinutesAndSeconds() {
        for (n in 1..90) {
            val clock = "${n / 60}.${(n % 60).toString().padStart(2, '0')}"
            assertEquals(n, clip("[video, $clock]").seconds)
        }
        assertEquals(65, clip("[video, 001.05]").seconds)
    }

    @Test fun invalidDurationsStayLiteralWithTheLegacyWarning() {
        val bad = listOf("0.00", "0.60", "1.31", "0.4", "0.420", "1:02", "-1.00", "2147483647.59", "9".repeat(80) + ".00")
        for (clock in bad) {
            val text = "[video, $clock] test"
            val result = extract(text)
            assertEquals(text, result.value.caption)
            assertTrue(result.value.media.isEmpty())
            assertEquals(ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN, result.warnings.single().code)
        }
    }

    @Test fun loopsVoiceAndOtherTagsKeepTheirGrammar() {
        val result = extract("[video loop test] [voice note, 0.38] [2 photos] [forwarded: X] [x]")
        assertTrue(result.warnings.isEmpty())
        assertEquals("[x]", result.value.caption)
        val expected = listOf(Media.VideoLoop("test"), Media.Voice(38), Media.Photo(2), Media.ForwardBundle("X"))
        assertEquals(expected, result.value.media)
        assertNull(result.value.clipBodyOrNull())
        assertEquals(Media.VideoLoop(""), extract("[video loop]").value.media.single())
        assertEquals("[audio]", extract("[audio]").value.caption)
        assertNull(ClipTag.parse("video loop 0.42"))
    }

    @Test fun forwardingStaysOnTheMessageAndMixedMediaCannotBeDropped() {
        val result = extract("[forwarded] [video, 0.42] X").value
        assertEquals(Media.ForwardedLabel, result.media.first())
        assertEquals(clip("[video, 0.42] X"), result.clipBodyOrNull())
        assertNull(extract("[video, 0.42] [photo]").value.clipBodyOrNull())
        assertNull(extract("[video, 0.42] [video, 0.10]").value.clipBodyOrNull())
    }

    @Test fun onlyClipsRaiseTheMinorFloorAndNewerVersionsSurvive() {
        val legacy = listOf(Body.Text("[video, 0.42]"), Body.Media("loop"), Body.Media("voice", seconds = 42))
        val mixed = legacy + clip("[video, 0.42]")
        assertEquals(0, clipPackMinor(0, 7, emptyList()))
        assertEquals(3, clipPackMinor(3, 7, legacy))
        assertEquals(7, clipPackMinor(3, 7, mixed))
        assertEquals(7, clipPackMinor(7, 7, mixed + mixed))
        assertEquals(9, clipPackMinor(9, 7, mixed))
        assertFailsWith<IllegalArgumentException> { clipPackMinor(0, 0, mixed) }
    }

    @Test fun fourVisiblePreviewCallPatternsHaveOnePhraseWithoutCaption() {
        val body = clip("[video, 0.42] X")
        val preview = checkNotNull(ClipPreview.from(body))
        val formatter = MediaPreviews(Lexicon(mapOf("media.video.duration" to "Video {duration}")))
        // Simulate list, notice, shade and quote callers supplying different caption arguments.
        for (caption in listOf(body.caption, null, "", "  X  ")) {
            assertEquals(MediaPreview("clip", "Video 0:42"), formatter.format(preview, caption))
        }
    }

    @Test fun lexiconControlsOrderAndTimeIsZeroPadded() {
        val preview = checkNotNull(ClipPreview.from(clip("[video, 1.05]")))
        val formatter = MediaPreviews(Lexicon(mapOf("media.video.duration" to "{duration} · V")))
        assertEquals("1:05 · V", formatter.format(preview).text)
        assertNull(ClipPreview.from(Body.Media("clip")))
        assertNull(ClipPreview.from(Body.Media("clip", seconds = 91)))
        assertNull(ClipPreview.from(Body.Media("loop", seconds = 6)))
    }

    @Test fun loopAndVoiceCaptionFormattingStayIntact() {
        val formatter = MediaPreviews(Lexicon(mapOf(
            LexKeys.MEDIA_VIDEO_LOOP to "Loop",
            LexKeys.MEDIA_VOICE_DURATION to "Voice {duration}",
            LexKeys.MEDIA_CAPTION to "{phrase} / {caption}",
        )))
        assertEquals(MediaPreview("loop", "Loop"), formatter.format(PreviewMedia.Loop))
        assertEquals("Voice 0:38 / X", formatter.format(PreviewMedia.Voice(38000), "X").text)
    }
}

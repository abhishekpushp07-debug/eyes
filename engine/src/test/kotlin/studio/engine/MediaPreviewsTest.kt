package studio.engine

import studio.engine.query.MediaPreview
import studio.engine.query.MediaPreviews
import studio.engine.query.PreviewMedia
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals

// Counts and times are a small multilingual-safe lexicon fixture.
@Suppress("MagicNumber")
class MediaPreviewsTest {
    private val formatter = MediaPreviews(Lexicons.defaults)

    @Test
    fun everyKindUsesTheSameLeadingGlyphAndLocalizedPhrase() {
        val cases =
            mapOf(
                PreviewMedia.Photo(1) to MediaPreview("photo", "Photo"),
                PreviewMedia.Photo(3) to MediaPreview("photo", "3 photos"),
                PreviewMedia.Screenshot to MediaPreview("screenshot", "Screenshot"),
                PreviewMedia.Scan to MediaPreview("scan", "Scan"),
                PreviewMedia.Voice(38_000L) to MediaPreview("voice", "Voice note 0:38"),
                PreviewMedia.Voice(61_999L) to MediaPreview("voice", "Voice note 1:01"),
                PreviewMedia.Document("sample.txt") to MediaPreview("doc", "Document sample.txt"),
                PreviewMedia.Forward(1) to MediaPreview("forward", "1 forwarded message"),
                PreviewMedia.Forward(4) to MediaPreview("forward", "4 forwarded messages"),
                PreviewMedia.Items(listOf("A", "B")) to MediaPreview("forward", "Forwarded A · B"),
                PreviewMedia.Location("Station") to MediaPreview("location", "Location Station"),
                PreviewMedia.Ride("Arrived") to MediaPreview("ride", "Ride · Arrived"),
                PreviewMedia.Loop to MediaPreview("loop", "Video loop"),
            )
        for ((body, expected) in cases) assertEquals(expected, formatter.format(body))
    }

    @Test
    fun authoredCaptionFollowsThePhraseWithoutTemplateExpansion() {
        val body = PreviewMedia.Photo(1)
        assertEquals("Photo — {phrase}", formatter.format(body, "{phrase}").text)
        assertEquals("Photo", formatter.format(body, " ").text)
    }
}

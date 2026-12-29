package studio.engine.query

import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent

/** Only metadata already visible to the player belongs in this projection. */
internal data class MediaDetails(
    val place: String? = null,
    val forwardCount: Int? = null,
    val itemTitles: List<String> = emptyList(),
)

internal class MediaProjection(
    private val words: Lexicon,
) {
    private val phrases = MediaPreviews(words)

    /** Check visibility before asking for either the operation or its bound metadata. */
    fun revealed(
        visible: Boolean,
        details: () -> MediaDetails = { MediaDetails() },
        read: () -> Op,
    ): MediaPreview? {
        if (!visible) return null
        return when (val op = read()) {
            is Op.Say -> message(op.body, details)
            is Op.Sys -> event(op.event)
            else -> null
        }
    }

    private fun message(
        body: Body,
        details: () -> MediaDetails,
    ): MediaPreview? =
        when (body) {
            is Body.Text -> null
            is Body.Doc -> phrases.format(PreviewMedia.Document(body.name))
            is Body.Forward -> forward(body, details())
            is Body.Media -> media(body, details)
        }

    private fun media(
        body: Body.Media,
        details: () -> MediaDetails,
    ): MediaPreview {
        val value =
            when (body.kind) {
                "photo" -> PreviewMedia.Photo(maxOf(SINGLE, body.count, body.assets.size))
                "screenshot" -> PreviewMedia.Screenshot
                "scan" -> PreviewMedia.Scan
                "voice", "video" -> timed(body)
                "video.loop" -> PreviewMedia.Loop
                "location.pin" -> return location(body.caption, details().place)
                else -> return attachment()
            }
        return phrases.format(value, body.caption)
    }

    private fun timed(body: Body.Media): PreviewMedia {
        val length = (body.seconds ?: ZERO) * MILLIS_PER_SECOND
        return if (body.kind == "voice") PreviewMedia.Voice(length) else PreviewMedia.Film(length)
    }

    private fun location(
        caption: String,
        place: String?,
    ): MediaPreview {
        val label = place?.takeUnless { it.isBlank() } ?: caption
        return phrases.format(PreviewMedia.Location(label), caption.takeUnless { it == label })
    }

    private fun forward(
        body: Body.Forward,
        details: MediaDetails,
    ): MediaPreview {
        val count = details.forwardCount
        if (count != null && count >= ZERO) return phrases.format(PreviewMedia.Forward(count))
        // The IR keeps the authored description intact. Never split translated names on punctuation.
        val labels = details.itemTitles.ifEmpty { listOf(body.what) }
        return phrases.format(PreviewMedia.Items(labels))
    }

    private fun event(event: SysEvent): MediaPreview? =
        when (event.kind) {
            "ride.update", "ride.shared" -> {
                phrases.format(PreviewMedia.Ride(event.fields["status"].orEmpty()))
            }

            "msg.media" -> {
                when (event.fields["kind"]) {
                    "photo" -> phrases.format(PreviewMedia.Photo(SINGLE), event.fields["desc"])
                    "document" -> phrases.format(PreviewMedia.Document(event.fields["desc"].orEmpty()))
                    else -> attachment()
                }
            }

            else -> {
                null
            }
        }

    private fun attachment() = MediaPreview("attachment", words.text(LexKeys.MEDIA_ATTACHMENT))

    private companion object {
        const val SINGLE = 1
        const val ZERO = 0
        const val MILLIS_PER_SECOND = 1000L
    }
}

internal fun MediaPreview.threadPreview(
    sender: String? = null,
    receipt: ListReceipt? = null,
): ThreadPreview = ThreadPreview(ListPreviewKind.MEDIA, text, sender, receipt, glyph)

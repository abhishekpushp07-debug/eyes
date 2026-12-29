package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaMessage
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta

internal fun lowerMessage(
    item: Item.Message,
    from: ContactId,
    parsed: MediaMessage?,
    at: StoryInstant?,
): List<Op> =
    messageBodies(item, parsed).map {
        val forwarded = parsed?.media.orEmpty().contains(Media.ForwardedLabel)
        Op.Say(from, it, at, SayMeta(forwarded = forwarded, dated = ':' !in item.time))
    }

/** What stands in the bubbles of one line of the script. A forwarded bundle with words under it is two. */
internal fun messageBodies(
    item: Item.Message,
    parsed: MediaMessage?,
): List<Body> {
    val caption = parsed?.caption ?: item.text
    val tags = parsed?.media.orEmpty()
    val payloads =
        tags
            .filterNot { it == Media.ForwardedLabel }
            .mapIndexed { index, media ->
                tagBody(media, caption.takeIf { index == tags.indices.first }.orEmpty())
            }.filterNotNull()
    return when {
        payloads.isEmpty() -> listOf(Body.Text(caption))
        payloads.first() is Body.Forward && caption.isNotEmpty() -> payloads + Body.Text(caption)
        else -> payloads
    }
}

internal fun tagBody(
    media: Media,
    caption: String,
): Body? =
    when (media) {
        is Media.Photo -> Body.Media("photo", count = media.count, caption = caption)
        is Media.Screenshot -> Body.Media("screenshot", count = media.count, caption = caption)
        is Media.Scan -> Body.Media("scan", count = media.count, caption = caption)
        is Media.VideoLoop -> Body.Media("video.loop", caption = caption.ifEmpty { media.description })
        is Media.Video -> Body.Media("video", seconds = media.seconds, caption = caption)
        Media.LocationPin -> Body.Media("location.pin", caption = caption)
        is Media.Voice -> Body.Media("voice", seconds = media.seconds, caption = caption, transcript = media.transcript)
        is Media.ForwardBundle -> Body.Forward(media.what)
        Media.ForwardedLabel -> null
    }

package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaMessage
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.ir.words

internal fun lowerMessage(
    item: Item.Message,
    from: ContactId,
    parsed: MediaMessage?,
    at: StoryInstant?,
): List<Op> {
    val meta = SayMeta(forwarded = Media.ForwardedLabel in parsed?.media.orEmpty(), dated = ':' !in item.time)
    return bodies(item, parsed).map { Op.Say(from, it, at, meta) }
}

/** The words of the bubble in which his own words stand, as the phone will show them. What he forwards may hold them too. */
internal fun SeasonEpisode.words(item: Item.Message): String {
    val parsed = media[item.ref]
    val own = parsed?.caption.orEmpty()
    val bubbles = bodies(item, parsed).map(Body::words)
    return bubbles.lastOrNull { own.isNotEmpty() && it == own } ?: bubbles.first { own in it }
}

/** What stands in the bubbles of one line of the script. A forwarded bundle with words under it is two. */
internal fun bodies(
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

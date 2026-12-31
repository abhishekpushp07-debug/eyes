package studio.script.compiler.check

import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode

/** Use the visible caption and payloads after voice pairing, matching lowerMessage. */
internal fun SeasonEpisode.messageWords(message: Item.Message): List<String> {
    val bound = media[message.ref] ?: return listOf(message.text)
    return buildList {
        add(bound.caption)
        var captionAvailable = bound.caption.isNotEmpty()
        for (part in bound.media) {
            when (part) {
                Media.ForwardedLabel -> continue
                is Media.ForwardBundle -> add(part.what)
                is Media.Voice -> part.transcript?.let { add(it) }
                is Media.VideoLoop -> if (!captionAvailable) add(part.description)
                else -> Unit
            }
            captionAvailable = false
        }
    }
}

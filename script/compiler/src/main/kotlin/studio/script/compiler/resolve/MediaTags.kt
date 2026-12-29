package studio.script.compiler.resolve

import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.assets.FilmKind
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

public sealed interface Media {
    public data class Photo(
        val count: Int,
    ) : Media

    public data class Screenshot(
        val count: Int,
    ) : Media

    public data class Scan(
        val count: Int,
    ) : Media

    public data class VideoLoop(
        val description: String,
    ) : Media

    /** A film with its length, where a loop is a picture that moves. */
    public data class Video(
        val seconds: Int,
    ) : Media

    public data object LocationPin : Media

    public data class Voice(
        val seconds: Int,
        val transcript: String? = null,
    ) : Media

    public data class ForwardBundle(
        val what: String,
    ) : Media

    public data object ForwardedLabel : Media
}

public data class MediaMessage(
    val caption: String,
    val media: List<Media>,
)

public object MediaTags {
    private const val SECONDS_PER_MINUTE = 60
    private const val MIN_COUNT = 1
    private const val SUPPORTED = "photo, screenshot, scan, video, video loop, location pin, voice note and forwarded"
    private val bracketed = Regex("""\[([^\[\]]+)]""")
    private val counted = Regex("""(?:([0-9]+) )?(photos?|screenshots?|scans?)""")
    private val duration = Regex("""(voice note|video), ([0-9]+)\.([0-5][0-9])""")
    private val mediaWords =
        setOf(
            "photo",
            "photos",
            "screenshot",
            "screenshots",
            "scan",
            "scans",
            "video",
            "location",
            "voice",
            "forwarded",
        )
    private val unsupportedWords =
        setOf("audio", "document", "file", "gif", "image", "jpeg", "mp3", "pdf", "png", "sticker")

    public fun extract(episode: EpisodeAst): Checked<Map<SourceRef, MediaMessage>> {
        val warnings = mutableListOf<Problem>()
        val rows =
            episode.items.filterIsInstance<Item.Message>().associate { message ->
                val result = extract(message)
                warnings.addAll(result.warnings)
                message.ref to result.value
            }
        return Checked(rows, warnings)
    }

    public fun extract(message: Item.Message): Checked<MediaMessage> {
        val media = mutableListOf<Media>()
        val warnings = mutableListOf<Problem>()
        val caption =
            bracketed.replace(message.text) { match ->
                val (tag) = match.destructured
                val value = parse(tag)
                if (value == null) {
                    if (looksLikeMedia(tag)) {
                        warnings.add(
                            Problem(
                                ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN,
                                Severity.WARNING,
                                "Unsupported media tag '${match.value}'. Supported tags are $SUPPORTED.",
                                message.ref,
                            ),
                        )
                    }
                    match.value
                } else {
                    media.add(value)
                    tooLong(match.value, value, message.ref)?.let(warnings::add)
                    ""
                }
            }
        return Checked(MediaMessage(if (media.isEmpty()) caption else caption.trim(), media.toList()), warnings)
    }

    /** A film comes out of `tools/video/intake.py`, which lets none in that is longer. A draft may promise one. */
    private fun tooLong(
        tag: String,
        media: Media,
        ref: SourceRef,
    ): Problem? {
        val most = FilmKind.CLIP.seconds
        if (media !is Media.Video || media.seconds <= most) return null
        val told = "$tag runs ${media.seconds} seconds and may run $most. Cut the film, or send it in two messages"
        return Problem(ProblemCode.BIND_CLIP_INVALID, Severity.WARNING, told, ref)
    }

    private fun parse(tag: String): Media? =
        when {
            tag == "location pin" -> {
                Media.LocationPin
            }

            tag == "forwarded" -> {
                Media.ForwardedLabel
            }

            tag.startsWith("forwarded: ") && tag.substringAfter(": ").isNotBlank() -> {
                Media.ForwardBundle(tag.substringAfter(": "))
            }

            tag == "video loop" || tag.startsWith("video loop ") -> {
                Media.VideoLoop(tag.removePrefix("video loop").trim())
            }

            else -> {
                timed(tag) ?: countedPicture(tag)
            }
        }

    private fun timed(tag: String): Media? {
        val (kind, minutesText, secondsText) = duration.matchEntire(tag)?.destructured ?: return null
        val minutes = minutesText.toIntOrNull() ?: return null
        val seconds = minutes.toLong() * SECONDS_PER_MINUTE + secondsText.toInt()
        if (seconds > Int.MAX_VALUE) return null
        return if (kind == "video") Media.Video(seconds.toInt()) else Media.Voice(seconds.toInt())
    }

    private fun countedPicture(tag: String): Media? {
        val match = counted.matchEntire(tag) ?: return null
        val (amount, kind) = match.destructured
        val count =
            (if (amount.isEmpty()) MIN_COUNT else amount.toIntOrNull())?.takeIf { it >= MIN_COUNT } ?: return null
        return when (kind.removeSuffix("s")) {
            "photo" -> Media.Photo(count)
            "screenshot" -> Media.Screenshot(count)
            else -> Media.Scan(count)
        }
    }

    private fun looksLikeMedia(tag: String): Boolean {
        val first = tag.substringBefore(' ')
        val label = if (first.isNotEmpty() && first.all { it.isDigit() }) tag.substringAfter(' ') else tag
        val word = label.substringBefore(' ').trimEnd(',', ':').lowercase()
        return word in mediaWords || word in unsupportedWords
    }
}

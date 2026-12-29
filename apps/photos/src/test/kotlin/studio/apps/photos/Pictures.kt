package studio.apps.photos

import kotlinx.collections.immutable.toImmutableList
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef
import studio.script.model.ir.PictureMetadata
import studio.script.model.story.Photo
import studio.script.model.story.PictureFacts

private const val YEAR = 2031
private const val MONTH = 5
private const val NOON = 720
private const val FIRST = 0

internal fun may(day: Int) = StoryDate(YEAR, MONTH, day)

internal fun frame(
    id: String,
    day: Int? = null,
    alt: String? = null,
    aspect: String = "4:3",
    placeholder: Boolean = false,
): Frame {
    val picture = alt?.let { PictureMetadata(it, emptyList()) }
    val made = day?.let { StoryInstant(may(it), StoryClock(NOON)) }
    return Frame(AssetRef(id, "image", placeholder, aspect, picture = picture), PictureFacts(made = made))
}

/** One picture of a day in May, a burst when it has several frames. */
@Suppress("LongParameterList") // A picture has that many sides, and a test names only the one it is about.
internal fun picture(
    id: String,
    day: Int? = null,
    kind: Photo.Kind = Photo.Kind.PHOTO,
    frames: Int = 1,
    seconds: Int? = null,
    aspect: String = "4:3",
    placeholder: Boolean = false,
): Picture {
    val files = List(frames) { frame(if (it == FIRST) id else "$id-$it", day, null, aspect, placeholder) }
    return Picture(id, kind, files.toImmutableList(), day?.let(::may), seconds)
}

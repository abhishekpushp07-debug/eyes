package studio.apps.photos

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.GalleryView
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata
import studio.script.model.story.Photo
import studio.script.model.story.PictureFacts

private const val YEAR = 2031
private const val MONTH = 5
private const val NOON = 720
private const val FIRST = 0

internal fun may(day: Int) = StoryDate(YEAR, MONTH, day)

@Suppress("LongParameterList") // The same sides as below, for one file.
internal fun frame(
    id: String,
    day: Int? = null,
    alt: String? = null,
    aspect: String = "4:3",
    placeholder: Boolean = false,
    regions: List<ImageRegion> = emptyList(),
): GalleryView.Frame {
    val picture = PictureMetadata(alt, regions).takeIf { alt != null || regions.isNotEmpty() }
    val made = day?.let { StoryInstant(may(it), StoryClock(NOON)) }
    val art = AssetRef(id, "image", placeholder, aspect, picture = picture)
    return GalleryView.Frame(AssetId(id), art, PictureFacts(made = made))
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
    regions: List<ImageRegion> = emptyList(),
): Picture {
    val files =
        List(frames) { frame(if (it == FIRST) id else "$id-$it", day, null, aspect, placeholder, regions) }
    val at = files.first().facts.made
    return Picture(GalleryView.Picture(files.toPersistentList(), kind, null, persistentListOf(), at, null), seconds)
}

internal fun Picture.thrown(daysLeft: Int): Picture = copy(held = held.copy(daysLeft = daysLeft))

/** One phone. An album holds the pictures at the places named, and a closed one holds nothing that can be seen. */
internal fun gallery(
    pictures: List<Picture>,
    albums: Map<String, Collection<Int>?> = emptyMap(),
    bin: List<Picture> = emptyList(),
): Gallery {
    val inside = albums.flatMap { (name, places) -> places.orEmpty().map { it to name } }.toMap()
    val held = pictures.mapIndexed { index, it -> it.held.copy(album = inside[index]) }
    val shelves =
        albums.map { (name, places) ->
            val cover = places?.firstOrNull()?.let { held[it].cover }
            GalleryView.Album(name, name, places?.size, cover)
        }
    val view =
        GalleryView(
            PhoneId("phone"),
            held.toPersistentList(),
            shelves.toPersistentList(),
            bin
                .map {
                    it.held
                }.toPersistentList(),
        )
    val lengths = (pictures + bin).associate { it.held.cover.asset to it.seconds }
    return Gallery(view, lengths::get)
}

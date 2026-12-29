package studio.apps.photos

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.photos.view.Clip
import studio.engine.query.GalleryView
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmWords
import studio.script.model.story.Photo
import studio.script.model.story.PictureFacts
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.VideoSlot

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
    clip: Clip? = null,
    aspect: String = "4:3",
    placeholder: Boolean = false,
    regions: List<ImageRegion> = emptyList(),
): Picture {
    val files =
        List(frames) { frame(if (it == FIRST) id else "$id-$it", day, null, aspect, placeholder, regions) }
    val at = files.first().facts.made
    // Under the name of a film the engine finds no picture. Its poster comes from the table of films.
    val shown = if (clip == null) files else files.map { it.copy(art = null) }
    return Picture(GalleryView.Picture(shown.toPersistentList(), kind, null, persistentListOf(), at, null), clip)
}

/** A film whose poster is a painted picture of its own name, two pictures a second. */
@Suppress("MagicNumber") // The numbers of a film are its data.
internal fun clip(
    id: String,
    seconds: Int,
    words: FilmWords = FilmWords(),
    player: VideoSlot? = null,
    regions: List<ImageRegion> = emptyList(),
): Clip {
    val size = FilmSize(seconds * 2, 2, 16, 9)
    val def = FilmDef(AssetId(id), size, FilmStills(AssetId(id), FilmStrip(AssetId(id), 1, 1)), words)
    val file = AssetRef(id, "clip", placeholder = false)
    val marks = PictureMetadata(null, regions).takeIf { regions.isNotEmpty() }
    val poster = AssetRef(id, "image", placeholder = false, aspect = "16:9", picture = marks)
    return Clip(def, checkNotNull(size.clock), PhoneClip(file, poster, size.frames, size.fps), player)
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
    val clips = (pictures + bin).mapNotNull { picture -> picture.clip?.let { picture.held.cover.asset to it } }
    return Gallery(view, clips.toMap())
}

package studio.script.compiler.assets

import studio.script.model.story.FrameClock
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer

private const val SMALL_SIDE = 360
private const val LARGE_SIDE = 540
private const val CLIP_SECONDS = 90
private const val OPENING_SECONDS = 120

internal enum class FilmSize(
    val shortSide: Int,
) {
    SMALL(SMALL_SIDE),
    LARGE(LARGE_SIDE),
}

internal enum class FilmKind(
    val seconds: Int,
) {
    CLIP(CLIP_SECONDS),
    OPENING(OPENING_SECONDS),
}

internal enum class FilmFault(
    val meaning: String,
) {
    BIND_FILM_BROKEN("This is not a whole MP4 film with one picture track"),
    BIND_FILM_CODEC("The picture is not H.264 Baseline or Main, which every phone can play"),
    BIND_FILM_RATE("The frames do not come at one whole number a second"),
    BIND_FILM_KEYS("The key frames stand more than half a second apart"),
    BIND_FILM_CUT("The file hides some of its frames, so frame numbers would be wrong"),
    BIND_FILM_ORDER("The pictures stand before the head of the file, so it cannot start at once"),
    BIND_FILM_SIDE("The short side is not the one of this size"),
    BIND_FILM_LENGTH("The film runs too long"),
    BIND_FILM_NOTES("The file carries notes, which can name a place, a person or a device. Send it through intake.py"),
    BIND_FILM_PAIR("The small and the large file do not have the same frames"),
}

/** [codec] is the name in the file, avc1 for H.264. [profile] is null when it is another codec. */
internal data class FilmPicture(
    val width: Int,
    val height: Int,
    val codec: String,
    val profile: Int?,
)

/** [fps] is null when there is no one whole rate. [keyDistance] is the most frames from a key frame to the next. */
internal data class FilmTime(
    val frames: Int,
    val fps: Int?,
    val seconds: Double,
    val keyDistance: Int,
)

/** [whole]: every frame in the file is shown, from frame 0 at time 0. [headFirst]: it can start before all is there. */
internal data class FilmHeader(
    val picture: FilmPicture,
    val time: FilmTime,
    val hasSound: Boolean,
    val whole: Boolean,
    val headFirst: Boolean,
)

internal sealed interface FilmReading {
    data class Broken(
        val reason: String,
    ) : FilmReading

    /** [notes]: whoever made the file left words in it. */
    data class Film(
        val header: FilmHeader,
        val notes: Boolean = false,
    ) : FilmReading
}

/** What a film file says of itself, read without decoding a picture. Any bytes give an answer, none an exception. */
internal fun readFilm(bytes: ByteArray): FilmReading =
    try {
        ByteBuffer.wrap(bytes).run { FilmReading.Film(header(), hasNotes()) }
    } catch (broken: IllegalArgumentException) {
        FilmReading.Broken(broken.message ?: SHORT)
    } catch (_: BufferUnderflowException) {
        FilmReading.Broken(SHORT)
    } catch (_: IndexOutOfBoundsException) {
        FilmReading.Broken(SHORT)
    }

/** Everything that keeps this one file out of a title. */
internal fun FilmReading.faults(
    size: FilmSize,
    kind: FilmKind = FilmKind.CLIP,
): List<FilmFault> {
    val (header, notes) = this as? FilmReading.Film ?: return listOf(FilmFault.BIND_FILM_BROKEN)
    val (picture, time) = header
    val slowEnough = time.fps == null || time.keyDistance * KEYS_PER_SECOND <= time.fps
    return listOfNotNull(
        FilmFault.BIND_FILM_CODEC.takeUnless { picture.profile in PROFILES },
        FilmFault.BIND_FILM_RATE.takeIf { time.fps == null },
        FilmFault.BIND_FILM_KEYS.takeUnless { slowEnough },
        FilmFault.BIND_FILM_CUT.takeUnless { header.whole },
        FilmFault.BIND_FILM_ORDER.takeUnless { header.headFirst },
        FilmFault.BIND_FILM_SIDE.takeUnless { minOf(picture.width, picture.height) == size.shortSide },
        FilmFault.BIND_FILM_LENGTH.takeIf { time.seconds > kind.seconds },
        FilmFault.BIND_FILM_NOTES.takeIf { notes },
    )
}

/** The frames of a clip as the bindings count them. Null when it cannot be read or keeps no constant rate. */
public fun clockOf(clip: ByteArray): FrameClock? {
    val time = (readFilm(clip) as? FilmReading.Film)?.header?.time
    return time?.fps?.let { FrameClock.of(time.frames, it) }
}

/** A frame has one number in both sizes, or a moment found in one would be missed in the other. */
internal fun samePictures(
    small: FilmReading,
    large: FilmReading,
): FilmFault? {
    val times = listOf(small, large).map { (it as? FilmReading.Film)?.header?.time ?: return null }
    return FilmFault.BIND_FILM_PAIR.takeIf { times.distinctBy { it.frames to it.fps }.size > ONE }
}

private const val SHORT = "It ends in the middle of a box"
private const val KEYS_PER_SECOND = 2
private const val BASELINE = 66
private const val MAIN = 77
private val PROFILES = setOf(BASELINE, MAIN)

private const val ONE = 1
private const val HALVES = 2
private const val NONE = 0
private const val NO_TICKS = 0L
private const val VIDEO = "vide"
private const val SOUND = "soun"
private val H264 = setOf("avc1", "avc3")

/** The boxes a film needs around its tracks, and nothing a person could be found by. */
private val STRUCTURE = "ftyp free mdat moov mvhd udta trak tkhd tref edts mdia".split(" ").toSet()

// Where the numbers stand in a box, counted from the end of its name.
private const val VERSION_BYTES = 4
private const val HANDLER = 8
private const val SCALE = 12
private const val LONG_SCALE = 20
private const val WIDTH = 24
private const val HEIGHT = 26
private const val PICTURE_BYTES = 78
private const val PROFILE = 1
private const val FIRST_SHIFT = 12
private const val SHORT_MASK = 0xffff
private const val BYTE_MASK = 0xff

private fun ByteBuffer.header(): FilmHeader {
    val names = boxes().map { it.name }.toList()
    val media = boxes().filter { it.name == "mdat" }.sumOf { it.body.limit().toLong() }
    val movie = only("moov")
    val tracks = movie.boxes().filter { it.name == "trak" }.groupBy({ it.body.handler() }) { it.body }
    val track = requireNotNull(tracks[VIDEO]?.singleOrNull()) { "It does not have one picture track" }
    val length = track.only("mdia").only("mdhd").scale()
    val tables = track.only("mdia").only("minf").only("stbl")
    val time = tables.time(tables.frames(media), length)
    return FilmHeader(
        picture = tables.only("stsd").picture(),
        time = time,
        hasSound = SOUND in tracks,
        whole = tables.shows(track.find("edts")?.find("elst"), time, movie.only("mvhd").scale()),
        headFirst = names.indexOf("moov") < names.indexOf("mdat"),
    )
}

/** Cameras and programs write where, when and with what. What intake.py makes has the box for it, with nothing inside. */
private fun ByteBuffer.hasNotes(): Boolean {
    val movie = only("moov")
    val holders = listOf(this, movie) + movie.boxes().filter { it.name == "trak" }.map { it.body }
    val inside = holders.flatMap { it.boxes() } + holders.mapNotNull { it.find("udta") }.flatMap { it.boxes() }
    return inside.any { box ->
        val empty =
            box.name == "meta" && box.body
                .from(VERSION_BYTES)
                .find("ilst")
                ?.hasRemaining() != true
        box.name !in STRUCTURE && !empty
    }
}

private fun ByteBuffer.from(offset: Int): ByteBuffer {
    require(offset <= limit()) { SHORT }
    return position(offset)
}

private fun ByteBuffer.handler(): String {
    val body = only("mdia").only("hdlr").from(HANDLER)
    return ByteArray(Int.SIZE_BYTES).also(body::get).toString(Charsets.ISO_8859_1)
}

/** Ticks a second. */
private fun ByteBuffer.scale(): Long {
    val ticks = from(if (isLong()) LONG_SCALE else SCALE).count()
    require(ticks > NONE) { "Its clock does not run" }
    return ticks
}

private fun ByteBuffer.isLong(): Boolean = get(NONE).toInt() == ONE

private fun ByteBuffer.frames(media: Long): Int {
    val sizes = only("stsz").from(VERSION_BYTES)
    val each = sizes.count()
    val frames = sizes.int
    require(frames > NONE) { "It has no frames" }
    val bytes = if (each > NONE) each * frames else (ONE..frames).sumOf { sizes.count() }
    require(bytes <= media) { "Some of its pictures are missing" }
    return frames
}

private fun ByteBuffer.time(
    frames: Int,
    scale: Long,
): FilmTime {
    val table = only("stts").from(VERSION_BYTES)
    val beats = mutableSetOf<Long>()
    var counted = NO_TICKS
    var ticks = NO_TICKS
    repeat(table.int) {
        val run = table.count()
        val beat = table.count()
        counted += run
        ticks += run * beat
        beats += beat
    }
    require(counted == frames.toLong()) { "It does not time each of its frames once" }
    val beat = beats.singleOrNull()?.takeIf { it > NONE && scale % it == NO_TICKS }
    val fps = beat?.let { FrameClock.of(frames, (scale / it).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }?.fps
    return FilmTime(frames, fps, ticks.toDouble() / scale, keyDistance(frames))
}

private fun ByteBuffer.keyDistance(frames: Int): Int {
    // Without this box every frame is a key frame.
    val keys = find("stss")?.from(VERSION_BYTES) ?: return ONE
    val count = keys.int
    require(count in ONE..keys.remaining() / Int.SIZE_BYTES) { "Its list of key frames is broken" }
    val stops = List(count) { keys.int } + (frames + ONE)
    val steps = stops.zipWithNext { key, next -> next - key }
    require(steps.all { it > NONE }) { "Its key frames are out of order" }
    return if (stops.first() == ONE) steps.max() else frames
}

private fun ByteBuffer.picture(): FilmPicture {
    val entries = from(VERSION_BYTES)
    require(entries.int == ONE) { "Its picture changes its form on the way" }
    val entry = requireNotNull(entries.boxes().firstOrNull()) { "Its picture has no form" }
    val body = entry.body
    val known = entry.name in H264
    return FilmPicture(
        width = body.getShort(WIDTH).toInt() and SHORT_MASK,
        height = body.getShort(HEIGHT).toInt() and SHORT_MASK,
        codec = entry.name.takeIf { name -> name.all { it.isLetterOrDigit() } } ?: "unknown",
        profile =
            if (known) {
                body
                    .from(PICTURE_BYTES)
                    .only("avcC")
                    .get(PROFILE)
                    .toInt() and BYTE_MASK
            } else {
                null
            },
    )
}

/** An edit list may start later than the first frame, end sooner than the last or wait in between. Then numbers lie. */
private fun ByteBuffer.shows(
    edits: ByteBuffer?,
    time: FilmTime,
    movieScale: Long,
): Boolean {
    val shift = find("ctts")?.getInt(FIRST_SHIFT)?.toLong() ?: NO_TICKS
    if (edits == null) return shift == NO_TICKS
    val long = edits.isLong()
    val count = edits.from(VERSION_BYTES).int
    val length = if (long) edits.long else edits.count()
    val from = if (long) edits.long else edits.int.toLong()
    val halfFrame = time.seconds / time.frames / HALVES
    return count == ONE && from == shift && length.toDouble() / movieScale > time.seconds - halfFrame
}

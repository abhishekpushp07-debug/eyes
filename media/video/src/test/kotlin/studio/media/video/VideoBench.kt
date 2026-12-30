package studio.media.video

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost

/** One engine with made-up decoders, and a clock that only the test moves. */
@Suppress("MagicNumber") // Frames and milliseconds of made-up films.
internal abstract class VideoBench {
    protected var now = 0L
    protected val decks = TestDecks { now }
    protected val voice = TestVoice()
    protected val log = mutableListOf<String>()
    protected val engine = StudioVideo(1, VideoHost(decks, voice, { now }, log::add))

    protected fun film(id: String) = ClipRef(AssetId(id), hasSmall = true, hasLarge = false, frameCount = 240, fps = 24)

    protected fun open(
        id: String,
        role: ClipRole = ClipRole.MAIN,
    ) = engine.open(film(id), role).let { checkNotNull(engine.at(role)) }.apply { window(null) }
}

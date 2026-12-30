package studio.media.video

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.host.stillVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@Suppress("MagicNumber") // Frames and milliseconds of a made-up film.
internal class StillVideoTest {
    private var now = 0L
    private val clip = ClipRef(AssetId("gone"), hasSmall = true, hasLarge = false, frameCount = 48, fps = 24)
    private val film = stillVideo { now }.open(clip)

    @Test
    fun aFilmWithoutItsFileKeepsItsClockToTheEndAndRunsAgain() {
        film.play()
        now += 500
        assertEquals(12, film.frame())
        film.pause()
        now += 5_000
        assertEquals(PlaybackState.Paused(12), film.state.value)
        film.seekTo(40)
        film.play()
        now += 5_000
        assertEquals(47, film.frame())
        assertEquals(PlaybackState.Ended, film.state.value)
        film.play()
        now += 250
        assertEquals(6, film.frame())
        assertFalse(film.live.value)
    }
}

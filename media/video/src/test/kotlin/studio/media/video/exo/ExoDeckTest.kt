package studio.media.video.exo

import android.graphics.SurfaceTexture
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodecList
import org.robolectric.shadows.ShadowSystemClock
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.host.rules.FilmFile
import studio.media.video.host.rules.FilmVoice
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost
import studio.media.video.host.rules.WindowPicture
import studio.media.video.time.FilmPiece
import java.time.Duration
import java.util.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val AVC = "video/avc"

/**
 * The real player on real files. Only the decoder is a stand-in: it hands out what it is given, with the times that are
 * written in the file, so the numbers of the frames are the player's own.
 */
@OptIn(UnstableApi::class)
@Suppress("MagicNumber") // Frames and milliseconds of two small films.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ExoDeckTest {
    private val yard = ClipRef(AssetId("yard"), hasSmall = false, hasLarge = true, frameCount = 96, fps = 24)
    private val street = ClipRef(AssetId("street"), hasSmall = false, hasLarge = true, frameCount = 60, fps = 30)
    private val seen = mutableListOf<Int>()
    private val log = mutableListOf<String>()
    private val opened = mutableListOf<Deck>()
    private var broken = false
    private val surface = Surface(SurfaceTexture(0))

    private object Quiet : FilmVoice {
        override fun take(
            pause: () -> Unit,
            volume: (Float) -> Unit,
        ) = true

        override fun give() = Unit
    }

    /** Writes down which pictures come. */
    private inner class Watched(
        private val decks: ExoDecks,
    ) : Decks by decks {
        override fun open(
            events: DeckEvents,
            small: Boolean,
        ): Deck =
            decks
                .open(
                    object : DeckEvents by events {
                        override fun shown(frame: Int) {
                            seen += frame
                            events.shown(frame)
                        }
                    },
                    small,
                ).also(opened::add)
    }

    private val decks =
        ExoDecks(RuntimeEnvironment.getApplication(), { film, _ ->
            javaClass.getResource("/films/$film.mp4")?.readBytes()?.let { bytes ->
                FilmFile.of { bytes.inputStream(0, if (broken) 9_000 else bytes.size) }
            }
        }, light = false)
    private val engine =
        StudioVideo(1, VideoHost(Watched(decks), Quiet, SystemClock::elapsedRealtime) { log += it })

    @BeforeTest
    fun aDecoderThatHandsOutWhatItIsGiven() {
        val format = MediaFormat().apply { setString(MediaFormat.KEY_MIME, AVC) }
        val level =
            CodecProfileLevel().apply {
                profile = CodecProfileLevel.AVCProfileHigh
                level = CodecProfileLevel.AVCLevel52
            }
        val can =
            MediaCodecInfoBuilder.CodecCapabilitiesBuilder
                .newBuilder()
                .setMediaFormat(format)
                .setIsEncoder(false)
                .setProfileLevels(arrayOf(level))
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
                .build()
        val name = "studio.test.avc"
        ShadowMediaCodecList.addCodec(
            MediaCodecInfoBuilder
                .newBuilder()
                .setName(name)
                .setIsEncoder(false)
                .setCapabilities(can)
                .build(),
        )
        ShadowMediaCodec.addDecoder(name, ShadowMediaCodec.CodecConfig(100_000, 100_000) { from, to -> to.put(from) })
    }

    @AfterTest
    fun close() {
        engine.close()
        surface.release()
    }

    /** The player works on a thread of its own. The clock only moves here. */
    private fun until(
        what: String,
        done: () -> Boolean,
    ) {
        repeat(4_000) {
            if (done()) return
            pass(2)
        }
        error("$what never came: seen $seen, log $log")
    }

    /** Long enough for a picture that should not have come. */
    private fun settle(): Unit = repeat(60) { pass(2) }

    private fun pass(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        Thread.sleep(1)
    }

    @Test
    fun everySeekStandsOnItsFrameAndOnNoOther() {
        val film = engine.open(yard).apply { attach(surface) }
        until("the first picture") { film.live.value }
        assertEquals(listOf(0), seen)
        val dice = Random(7)
        val frames = listOf(1, 2, 1, 0, 95, 94, 95, 12, 11, 24, 48) + List(40) { dice.nextInt(96) }
        for (frame in frames) {
            seen.clear()
            film.seekTo(frame)
            until("frame $frame") { opened.single().shown == frame }
            settle()
            assertTrue(seen.all { it == frame }, "$frame: $seen")
            assertEquals(PlaybackState.Paused(frame), film.state.value)
            assertEquals(frame, checkNotNull(yard.clock).frameAt(opened.single().millis))
        }
    }

    /** The new window would show the next frame, and a seek to where the player already is does nothing by itself. */
    @Test
    fun aFilmThatStandsKeepsItsFrameInAnotherWindow() {
        val film = engine.open(yard).apply { attach(surface) }
        until("the first picture") { film.live.value }
        for (frame in listOf(48, 24, 72, 13)) {
            film.seekTo(frame)
            until("frame $frame") { opened.single().shown == frame }
            settle()
            seen.clear()
            film.attach(Surface(SurfaceTexture(frame)))
            assertFalse(film.live.value)
            until("the picture") { film.live.value }
            settle()
            assertEquals(frame, seen.last(), "$seen")
            assertEquals(frame, film.frame())
        }
        assertEquals(1, opened.size)
    }

    /** From a wall to its own page: the new window is there before the old one goes. */
    @Test
    fun aFilmThatMovesToAnotherPageIsNotTakenAwayByItsOldWindow() {
        val film = engine.open(yard)
        val page = Surface(SurfaceTexture(1))
        film.attach(surface)
        until("the first picture") { film.live.value }
        film.attach(page)
        until("the picture in the new window") { film.live.value }
        (film as WindowPicture).detach(surface)
        settle()
        assertTrue(film.live.value)
        assertEquals(0, film.pictured)
        film.detach(page)
        assertTrue(!film.live.value && film.pictured == null)
        page.release()
    }

    @Test
    fun aDragEndsOnTheLastFrameAndTheFilmGoesOnFromThere() {
        val film = engine.open(yard).apply { attach(surface) }
        until("the first picture") { film.live.value }
        for (frame in 5..80 step 3) {
            film.seekTo(frame)
            pass(4)
        }
        until("the last frame") { opened.single().shown == 80 }
        settle()
        assertEquals(80, seen.last())
        seen.clear()
        film.play()
        until("the end") { film.state.value == PlaybackState.Ended }
        settle()
        assertEquals(seen.sorted(), seen)
        assertEquals(95, seen.last())
        assertEquals(95, film.frame())
        film.seekTo(40)
        until("frame 40") { opened.single().shown == 40 }
        settle()
        assertEquals(40, film.frame())
        assertEquals(40, seen.last())
        film.step(-1)
        until("frame 39") { opened.single().shown == 39 }
    }

    @Test
    fun whatHeSawWhenHeStoppedTheFilmStands() {
        val film = engine.open(yard).apply { attach(surface) }
        film.play()
        for (at in listOf(9, 30, 61)) {
            until("frame $at") { film.frame() >= at }
            film.pause()
            val stands = film.frame()
            settle()
            assertEquals(stands, opened.single().shown)
            assertEquals(stands, film.frame())
            film.play()
        }
    }

    @Test
    fun aLoopGoesRoundUntilTheNextFilmWaits() {
        val film = engine.sequence(street, loop = true)
        film.attach(surface)
        film.play()
        until("frame 50") { film.frame() >= 50 }
        until("the second pass") { film.frame() in 5..20 }
        seen.clear()
        film.next(yard)
        until("the next film") { film.current.value == yard.assetId }
        assertEquals(1, seen.count { it == 59 }, "$seen")
        assertTrue(film.frame() < 3)
        until("its end") { film.state.value == PlaybackState.Ended }
        settle()
        assertEquals(95, film.frame())
        assertEquals(95, seen.last())
        assertEquals(1, opened.size)
    }

    @Test
    fun aPieceBehindAnotherGoesRoundToo() {
        val film = engine.sequence(street)
        film.attach(surface)
        film.next(yard, loop = true)
        film.play()
        until("the loop") { film.current.value == yard.assetId && film.frame() > 90 }
        until("the second pass") { film.frame() in 3..20 }
        assertEquals(PlaybackState.Playing, film.state.value)
        assertEquals(1, seen.count { it == 95 }, "$seen")
    }

    /** A picture of the first film is on its way to the screen's thread when the second one is loaded. */
    @Test
    fun noPictureOfTheFilmBeforeIsTakenForOneOfThis() {
        val came = mutableListOf<Int>()
        val deck =
            decks.open(
                object : DeckEvents {
                    override fun shown(frame: Int) {
                        came += frame
                    }

                    override fun changed() = Unit

                    override fun lost(reason: String) = error(reason)

                    override fun gone() = error("gone")
                },
                small = false,
            )
        deck.surface(surface)
        deck.load(listOf(FilmPiece(yard, loop = false)), 0)
        deck.play()
        until("frame 20") { deck.shown >= 20 }
        val before = deck.shown
        repeat(20) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(10))
            Thread.sleep(2)
        }
        assertTrue(deck.shown > before)
        came.clear()
        deck.load(listOf(FilmPiece(street, loop = false)), 10)
        settle()
        until("the second film") { came.isNotEmpty() }
        assertEquals(listOf(10), came)
        deck.release()
    }

    @Test
    fun aFilmThatIsNotThereFailsAndABrokenOneTurnsToStills() {
        val none = engine.open(yard.copy(assetId = AssetId("nowhere"))).apply { attach(surface) }
        until("the fault") { none.state.value == PlaybackState.Failed("NO_FILE") }
        broken = true
        val half = engine.open(yard).apply { attach(surface) }
        half.play()
        until("the fault") { log.isNotEmpty() }
        assertFalse(half.live.value)
        assertEquals(PlaybackState.Playing, half.state.value)
        broken = false
        half.play()
        until("the picture") { half.live.value }
        assertEquals(3, opened.size)
    }
}

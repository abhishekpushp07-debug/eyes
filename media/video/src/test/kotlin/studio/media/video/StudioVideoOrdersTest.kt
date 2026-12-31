package studio.media.video

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.FilmPlayback
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whatever happens in whatever order: never a decoder too many, none left behind, none with a film that nobody sees
 * while another waits for it, and the frame of a plain clock.
 */
@Suppress("MagicNumber") // Seeds, odds and the lengths of made-up films.
internal class StudioVideoOrdersTest {
    @Test
    fun fiveThousandOrdersHoldNoMoreThanIsAllowedAndEndWithNone() {
        var held = 0
        var shown = 0
        for (seed in 1L..5_000) {
            val order = Order(seed, (seed % 3).toInt())
            try {
                repeat(60) { order.step() }
                order.end()
            } catch (failure: Throwable) {
                throw AssertionError("seed $seed: ${order.story.takeLast(12)}", failure)
            }
            held = maxOf(held, order.most)
            shown += order.shown
        }
        assertEquals(2, held)
        assertTrue(shown > 30_000, "only $shown pictures looked at")
    }

    private class Order(
        seed: Long,
        private var permits: Int,
    ) {
        private val dice = Random(seed)
        private var now = 0L
        private val decks = TestDecks { now }.also { it.allowed = permits }
        private val voice = TestVoice()
        private val engine = StudioVideo(permits, VideoHost(decks, voice, { now }) {})
        private val films = mutableMapOf<ClipRole, Watched>()
        private var visible = true
        val story = mutableListOf<String>()
        var most = 0
        var shown = 0

        private fun clip() =
            ClipRef(
                AssetId("film-${dice.nextInt(4)}"),
                true,
                false,
                24 * (1 + dice.nextInt(6)),
                listOf(24, 25, 30)[dice.nextInt(3)],
            ).let { it.copy(frameCount = it.fps * (1 + dice.nextInt(6))) }

        fun step() {
            decks.slow = dice.nextInt(4) == 0
            val film = films.values.toList().let { if (it.isEmpty()) null else it[dice.nextInt(it.size)] }
            when {
                film == null || dice.nextInt(12) == 0 -> open()
                !visible && dice.nextInt(3) == 0 -> around(ACTS.indexOf("background"))
                else -> act(film)
            }
            check()
        }

        private fun open() {
            val role = ClipRole.entries[dice.nextInt(3)]
            val clip = clip()
            val loop = dice.nextBoolean()
            story += "open $role ${clip.assetId}"
            val waits = films[ClipRole.NEXT]
            films.remove(role)
            if (role == ClipRole.MAIN && loop) engine.sequence(clip, true) else engine.open(clip, role)
            val film = checkNotNull(engine.at(role))
            if (film === waits?.film) films.remove(ClipRole.NEXT)
            val watched = waits?.takeIf { it.film === film }
            films[role] = watched ?: Watched(film, PlainClock(clip, role == ClipRole.MAIN && loop))
            if (dice.nextBoolean()) films.getValue(role).happens(ACTS.indexOf("window"))
        }

        private fun act(film: Watched) {
            val which = dice.nextInt(ACTS.size)
            story += ACTS[which]
            when (which) {
                0, 1, 2 -> pass(dice.nextInt(1_250) * 2)
                in 3..9 -> film.touch(which)
                in 10..13 -> around(which)
                else -> film.happens(which)
            }
        }

        private fun pass(ms: Int) {
            now += ms
            films.values.forEach { it.clock.pass(ms) }
        }

        private fun Watched.touch(which: Int) {
            val number = dice.nextInt(200) - 20
            when (which) {
                3, 4 -> {
                    film.play()
                    if (visible) clock.play()
                    if (visible) tired = false
                }

                5 -> {
                    film.pause()
                    clock.running = false
                }

                6 -> {
                    film.seekTo(number)
                    sought(number)
                }

                7 -> {
                    film.step(number / 20)
                    clock.running = false
                    sought(clock.frame() + number / 20)
                }

                8 -> {
                    film.speed(if (number % 2 == 0) 0.5f else 1f)
                    clock.half = number % 2 == 0
                }

                else -> {
                    val clip = clip()
                    val loop = dice.nextBoolean()
                    film.next(clip, loop)
                    clock.next(clip, loop, visible)
                }
            }
        }

        /** A picture that is right already is not fetched again. */
        private fun Watched.sought(frame: Int) {
            val there = decks.of(film)?.sim?.pictured == true && clock.standsOn(frame)
            if (!there) clock.seek(frame)
            aim = clock.frame().takeIf { decks.of(film)?.sim?.pictured == false }
        }

        private fun around(which: Int) =
            when (which) {
                10 -> {
                    permits = dice.nextInt(3)
                    decks.allowed = if (visible) permits else 0
                    engine.permit(permits)
                }

                11 -> {
                    visible = !visible
                    decks.allowed = if (visible) permits else 0
                    films.values.forEach { if (visible) it.tired = false else it.clock.running = false }
                    engine.foreground(visible)
                }

                12 -> {
                    films.values.forEach { it.tired = true }
                    engine.pressure()
                }

                else -> {
                    note()
                }
            }

        private fun note() {
            if (voice.pause != null) films[ClipRole.MAIN]?.clock?.running = false
            voice.note()
        }

        private fun Watched.happens(which: Int) =
            when (which) {
                14, 15 -> {
                    film.window(null)
                    window = true
                    left = false
                }

                16 -> {
                    film.detach()
                    window = false
                    left = true
                }

                17 -> {
                    if (decks.of(film) != null) tired = true
                    decks.of(film)?.events?.lost("CODEC")
                }

                18 -> {
                    films.values.remove(this)
                    film.close()
                }

                else -> {
                    landed = null
                    decks.of(film)?.sim?.picture(film.frame())
                    // Sent somewhere before its first picture, a film goes on from there and not from now.
                    aim?.takeIf { it == film.frame() }?.let(clock::stand)
                }
            }

        private fun entitled() {
            val seen = ClipRole.entries.mapNotNull(films::get).filter { visible && !it.left && !it.tired }
            val first = seen.take(permits).map { it.film }
            assertEquals(first.toSet(), decks.live.map { it.events }.toSet(), "who has one")
        }

        private fun check() {
            assertTrue(decks.live.size <= decks.allowed, "${decks.live.size} held")
            most = maxOf(most, decks.live.size)
            entitled()
            for (watched in films.values) {
                val film = watched.film
                val deck = decks.of(film)
                val live = film.live.value
                assertTrue(!live || (deck != null && watched.window), "a picture from nowhere")
                if (deck != null && watched.window && deck.sim.pictured) assertTrue(live, "a picture nobody is told of")
                if (live) shown++
                watched.compare(deck?.takeIf { it.sim.pictured })
            }
            val main = films[ClipRole.MAIN]?.film
            val heard = main?.state?.value == PlaybackState.Playing && decks.of(main)?.sim?.pictured == true
            assertEquals(heard, voice.pause != null, "the voice")
        }

        fun end() {
            films.values.toList().forEach { it.film.close() }
            assertTrue(decks.live.isEmpty() && voice.pause == null)
        }
    }

    private class Watched(
        val film: FilmPlayback,
        val clock: PlainClock,
        var window: Boolean = false,
    ) {
        /** Its window went away. One that never had any may wait with its first picture. */
        var left = false

        /** Its decoder failed or was called back, and he has not pressed play since. */
        var tired = false
        var landed: Deck? = null
        var aim: Int? = null

        /** A decoder begins with a whole frame, so each new one costs the part of a frame, once the film runs. */
        fun compare(deck: Deck?) {
            if (clock.running && deck != null && deck !== landed) clock.stand(clock.frame())
            if (clock.running || deck == null) landed = deck
            assertEquals(clock.frame(), film.frame())
            assertEquals(clock.clip.assetId, film.current.value)
            assertEquals(clock.running, film.state.value == PlaybackState.Playing)
        }
    }

    private companion object {
        val ACTS =
            listOf(
                "time",
                "time",
                "time",
                "play",
                "play",
                "pause",
                "seek",
                "step",
                "speed",
                "next",
                "permit",
                "background",
                "pressure",
                "window",
                "window",
                "detach",
                "lost",
                "note",
                "close",
                "picture",
            )
    }
}

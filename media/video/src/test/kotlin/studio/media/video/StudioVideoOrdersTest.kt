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
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whatever happens in whatever order: never a decoder too many, none left behind, and the frame of a plain clock. */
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
                    films.values.forEach { if (!visible) it.clock.running = false }
                    engine.foreground(visible)
                }

                12 -> {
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
                }

                16 -> {
                    film.detach()
                    window = false
                }

                17 -> {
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

        private fun check() {
            assertTrue(decks.live.size <= decks.allowed, "${decks.live.size} held")
            most = maxOf(most, decks.live.size)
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

    /** The same rules once more, written as plainly as can be. All films last whole seconds, all waits are even. */
    private class PlainClock(
        var clip: ClipRef,
        private var loop: Boolean,
    ) {
        private val waiting = mutableListOf<Pair<ClipRef, Boolean>>()
        private val length get() = clip.frameCount * 1_000 / clip.fps
        private var at = 0
        private var ended = false
        var running = false
        var half = false

        fun frame() = minOf(at * clip.fps / 1_000, clip.frameCount - 1)

        fun pass(ms: Int) {
            var left = if (half) ms / 2 else ms
            while (running && left > 0) {
                val here = minOf(left, length - at)
                at += here
                left -= here
                if (at == length) turn()
            }
        }

        private fun turn() {
            if (waiting.isEmpty() && !loop) {
                running = false
                ended = true
                return
            }
            at = 0
            val next = waiting.removeFirstOrNull() ?: return
            clip = next.first
            loop = next.second
        }

        fun play() {
            if (ended) at = 0
            ended = false
            running = true
        }

        fun standsOn(frame: Int) = !running && !ended && frame.coerceIn(0, clip.frameCount - 1) == frame()

        fun seek(frame: Int) {
            stand(frame)
            ended = false
        }

        fun stand(frame: Int) {
            at = ceil(frame.coerceIn(0, clip.frameCount - 1) * 1_000.0 / clip.fps).toInt()
        }

        fun next(
            clip: ClipRef,
            loop: Boolean,
            visible: Boolean,
        ) {
            waiting += clip to loop
            if (!ended) return
            turn()
            ended = false
            running = visible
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

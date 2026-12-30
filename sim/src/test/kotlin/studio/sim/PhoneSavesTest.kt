package studio.sim

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.Rng
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A save from any moment of the hour on three phones, opened again and played on, ends as if nobody had ever stopped. */
@Suppress("MagicNumber") // Rows and halves of a wait.
internal class PhoneSavesTest {
    private val data = LocalSimulation.three
    private val chosen = mutableMapOf<Pair<Int, Int>, Input>()
    private val moments = mutableListOf<Pair<Long, Place>>()

    @Test
    fun closedOrKilledAtAnyMomentTheHourEndsTheSame() {
        val whole =
            Evening(Memory()).use { evening ->
                evening.time.observe(evening.session.state) { frame ->
                    val now = evening.time.nowMs to frame.where()
                    if (moments.lastOrNull()?.second != now.second) moments += now
                }
                evening.play()
                evening.end()
            }
        // Every row, every change of phone and of the lock, and the middle of the wait that follows it.
        val stops = moments.zipWithNext { a, b -> listOf(a.first, (a.first + b.first) / 2) }.flatten().distinct()
        assertTrue(moments.size > ROWS, "${moments.size}")
        for (stop in stops) {
            val files = Memory()
            val (held, killed) =
                Evening(files, stop).use { evening ->
                    evening.play()
                    evening.session.state.value
                        .where() to files.copy()
                }
            Evening(files).use { evening ->
                val again =
                    evening.session.state.value
                        .where()
                // The next line may come at once. Nothing he had seen is gone, and the same phone lies in his hand.
                assertEquals(held.copy(row = again.row), again, "Closed at $stop ms")
                assertTrue(again.row in held.row..held.row + 1, "Closed at $stop ms: $held, $again")
                evening.play()
                assertEquals(whole, evening.end(), "Closed at $stop ms")
            }
            Evening(killed).use { evening ->
                evening.play()
                assertEquals(whole, evening.end(), "Killed at $stop ms")
            }
        }
        System.out.appendLine("${moments.size} moments, ${stops.size} stops, each closed once and killed once")
    }

    private data class Place(
        val episode: Int,
        val hand: PhoneId?,
        val row: Int,
        val locked: Boolean,
        val status: SessionStatus,
    )

    private fun SessionState.where() =
        Place(episode.episode, Phones.inHand(this)?.phone, view.revealed, director.locked, status)

    /** The real session on a virtual clock. The robot chooses once, and after every reload the same again. */
    private inner class Evening(
        private val files: Memory,
        private val stopAt: Long = Long.MAX_VALUE,
    ) : AutoCloseable {
        private val store = AtomicStore(files)
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    Loader(scope, Installed(), { store }, clock, dispatcher, dispatcher)
                },
                { MutableStateFlow(Unit) },
            )
        val session: TitleSession = open()

        private fun open(): TitleSession {
            var loaded: Outcome<TitleSession>? = null
            time.scope.launch { loaded = time.director.open(data.title.manifest.id) }
            time.advance(0)
            return assertIs<Outcome.Ok<TitleSession>>(assertNotNull(loaded)).value
        }

        fun play() {
            try {
                while (true) {
                    if (session.state.value.status != SessionStatus.EPISODE_ENDED) episode()
                    val next = session.state.value.episode.episode + 1
                    if (next > data.episodes.size) return
                    session.intent(Intent.StartEpisode(next))
                    advance(0)
                }
            } catch (_: Stopped) {
                return
            }
        }

        private fun episode() {
            val number = session.state.value.episode.episode
            val pack = data.episodes[number - 1]
            val saved =
                store
                    .load()
                    .getOrNull()
                    ?.current
                    ?.takeIf { it.key.episode == number }
            val start = saved?.let { World.start(data.title, pack, it.carry, it.seed) } ?: World.start(data.title, pack)
            val played = saved?.journal
            val step =
                if (played == null) {
                    Vm.run(pack, start)
                } else {
                    assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, played)).step
                }
            val base = played?.inputs?.size ?: 0
            val same =
                Policy<Input> { moves, history, rng ->
                    val at = number to base + history.size
                    val input = chosen.getOrPut(at) { Random<Input>().choose(moves, history, rng).input }
                    moves.first { it.input == input }
                }
            val run = LiveSession(session, data.title, pack, ::advance, step).run(same, Rng(number.toLong()))
            assertEquals(Stop.ENDED, run.stop, "Episode $number, $run")
        }

        private fun advance(ms: Long) {
            val left = stopAt - time.nowMs
            time.advance(minOf(ms, left))
            if (ms >= left) throw Stopped()
        }

        /** All that a player can find in it, and the facts of every evening. */
        fun end(): List<Any?> {
            val frame = session.state.value
            val places =
                data.title.cast.threads
                    .map { OpContext.InThread(it.id) } + OpContext.InScene
            shut()
            val file = assertNotNull(store.load().getOrNull())
            // To open a game again costs a second of playing, and nothing else.
            val evenings = file.season.results.map { it.copy(playSeconds = 0) }
            return listOf(frame.where()) + places.map { frame.view.items(it).toList() } + evenings +
                file.current?.journal
        }

        private fun shut() {
            session.intent(Intent.Close)
            time.advance(0)
        }

        override fun close() {
            if (session.state.value.status != SessionStatus.CLOSED) shut()
            time.close()
        }
    }

    private class Stopped : RuntimeException()

    private inner class Installed : PackSource {
        override suspend fun titles(): List<TitleId> = listOf(data.title.manifest.id)

        override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(data.title)

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(data.episodes[key.episode - 1])

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("No asset")
    }

    private class Memory(
        private val files: MutableMap<String, ByteArray> = mutableMapOf(),
    ) : FileSpace {
        fun copy() = Memory(files.toMutableMap())

        override fun read(name: String): ByteArray? = files[name]

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) {
            files[name] = bytes
        }

        override fun sync(name: String) = Unit

        override fun rename(
            from: String,
            to: String,
        ): Boolean {
            files[to] = files.remove(from) ?: return false
            return true
        }

        override fun delete(name: String) {
            files.remove(name)
        }

        override fun list(): PersistentList<String> = files.keys.toPersistentList()
    }

    private companion object {
        const val ROWS = 40
    }
}

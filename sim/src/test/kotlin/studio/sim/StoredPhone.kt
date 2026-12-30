package studio.sim

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertNotNull

/**
 * One phone with its store. A process may die on it, and the next one reads what was saved. Between two of them an update
 * may bring other [episodes]. Questions are answered from [answers]; to one without an answer he says nothing.
 */
internal class StoredPhone(
    private val title: TitlePack,
    var episodes: List<EpisodePack>,
    var answers: Map<Int, Input> = emptyMap(),
) : AutoCloseable {
    constructor(data: CompiledInputs) : this(data.title, data.episodes)

    private val store = AtomicStore(Shelf())
    private var time = process()

    private fun process() =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, Installed(), { store }, clock, worker, worker)
            },
            { MutableStateFlow(Unit) },
        )

    fun open(): TitleSession {
        var loaded: Outcome<TitleSession>? = null
        time.scope.launch { loaded = time.director.open(title.manifest.id) }
        time.advance(NOW)
        return assertNotNull(assertNotNull(loaded).getOrNull())
    }

    /** What the app asks of the session beside its frames. */
    fun <T : Any> ask(question: suspend () -> T): T {
        var answer: Outcome<T>? = null
        time.scope.launch { answer = Outcome.Ok(question()) }
        time.advance(NOW)
        return assertNotNull(assertNotNull(answer).getOrNull())
    }

    fun saved(): SaveFile = assertNotNull(store.load().getOrNull())

    /** He leaves the app, and later the phone needs the room. */
    fun stop(session: TitleSession) {
        session.intent(Intent.Pause)
        time.advance(NOW)
        time.close()
        time = process()
    }

    /** Take the phone up, open what asks for him, send what is written, until [done]. */
    fun play(
        session: TitleSession,
        done: (SessionState) -> Boolean,
    ): List<SessionState> {
        val frames = mutableListOf(session.state.value)
        session.intent(Intent.Resume)
        repeat(TICKS) {
            if (done(frames.last())) return frames
            next(session.state.value)?.let(session::intent)
            time.advance(TICK_MS)
            frames += session.state.value
        }
        error("Not reached: ${frames.last().call} ${frames.last().director.mode} ${frames.last().interaction}")
    }

    private fun next(state: SessionState): Intent? {
        val director = state.director
        val notice = director.notices.lastOrNull()
        return when {
            director.locked -> Intent.Unlock(notice)

            director.mode == DirectorMode.WAITING_FOCUS && notice != null -> Intent.Focus(notice.context)

            director.ready != null -> Intent.Play(Input.Send)

            director.mode == DirectorMode.IDLE -> answer(state)

            // Without a clock her line stays until he taps.
            director.timePolicy == TimePolicy.Untimed -> Intent.Hurry

            else -> null
        }
    }

    private fun answer(state: SessionState): Intent? {
        val asked = state.interaction ?: return null
        if (state.director.focus != asked.context) return Intent.Focus(asked.context)
        return answers[asked.index]?.let(Intent::Play)
    }

    override fun close() = time.close()

    private inner class Installed : PackSource {
        override suspend fun titles(): List<TitleId> = listOf(title.manifest.id)

        override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(title)

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
            Outcome.Ok(episodes.first { it.header.episode == key.episode })

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("No picture belongs to this night")
    }

    private class Shelf : FileSpace {
        private val files = mutableMapOf<String, ByteArray>()

        override fun read(name: String): ByteArray? = files[name]?.copyOf()

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) {
            files[name] = bytes.copyOf()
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
        const val NOW = 0L
        const val TICK_MS = 100L
        const val TICKS = 6_000
    }
}

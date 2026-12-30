package studio.sim

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertIs

/** One compiled episode with a save in memory: a player who may put the phone away and come back. */
internal class SavedTitle(
    private val title: TitlePack,
    private val pack: EpisodePack,
) : AutoCloseable {
    private val store = AtomicStore(Disk())
    private val time =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, Installed(), { store }, clock, worker, worker)
            },
            { MutableStateFlow(Unit) },
        )
    var director: TitleSession = open()
        private set

    fun advanceUntilIdle() = time.advanceUntilIdle()

    fun reopen() {
        director.intent(Intent.Close)
        advanceUntilIdle()
        director = open()
    }

    override fun close() = time.close()

    private fun open(): TitleSession {
        var opened: Outcome<TitleSession>? = null
        time.scope.launch { opened = time.director.open(title.manifest.id) }
        advanceUntilIdle()
        return assertIs<Outcome.Ok<TitleSession>>(opened).value
    }

    private inner class Installed : PackSource {
        override suspend fun titles(): List<TitleId> = listOf(title.manifest.id)

        override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(title)

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(pack)

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("Nobody looks at pictures here")
    }

    private class Disk : FileSpace {
        private val files = mutableMapOf<String, ByteArray>()

        override fun read(name: String) = files[name]?.copyOf()

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) {
            files[name] = bytes.copyOf()
        }

        override fun sync(name: String) = check(name in files)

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

        override fun list() = files.keys.toPersistentList()
    }
}

package studio.app.book3

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import studio.app.MemorySpace
import studio.engine.save.AtomicStore
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.InputStream

/** What a phone has written down of an evening. The app may be ended on one [EveningPhone], and the next one goes on. */
internal class EveningDisk {
    private val store = AtomicStore(MemorySpace({}))

    fun open(
        title: TitlePack,
        pack: EpisodePack,
        scope: CoroutineScope,
        clock: WallClock,
        worker: TestDispatcher,
    ): TitleSession {
        var opened: Outcome<TitleSession>? = null
        val loader = Loader(scope, Installed(title, pack), { store }, clock, worker, worker)
        scope.launch { opened = loader.open(title.manifest.id) }
        worker.scheduler.advanceUntilIdle()
        return checkNotNull(opened?.getOrNull()) { "$opened" }
    }

    private class Installed(
        private val title: TitlePack,
        private val pack: EpisodePack,
    ) : PackSource {
        override suspend fun titles(): List<TitleId> = listOf(title.manifest.id)

        override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(title)

        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(pack)

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("No picture is loaded on this evening")
    }
}

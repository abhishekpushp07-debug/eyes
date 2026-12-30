package studio.sim

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.FileSpace
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingView
import studio.engine.vm.Journal
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.InputStream
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertNotNull

/** Opens an evening again from the bytes of its save, as a phone does, and reads the record of its sitting. */
internal class HearingRecords(
    private val title: TitlePack,
    private val pack: EpisodePack,
) {
    /** The sitting with [revealed] rows on the screen. The [journal] is all that is known of the evening. */
    fun open(
        journal: Journal,
        world: World,
        revealed: Int,
    ): SittingView? = open(saved(journal, world, revealed))

    fun open(save: ByteArray): SittingView? {
        val steps = Steps()
        val scope = CoroutineScope(steps)
        val store = AtomicStore(Shelf(mutableMapOf(AtomicStore.MAIN to save)))
        val loader = Loader(scope, Shop(), { store }, Still, io = steps, dispatcher = steps)
        var opened: Outcome<TitleSession>? = null
        scope.launch { opened = loader.open(title.manifest.id) }
        steps.runUntil { opened != null }
        val session = assertNotNull(opened?.getOrNull(), "$opened")
        return SittingReader(session).view(session.state.value).also {
            scope.cancel()
            steps.runUntil { false }
        }
    }

    /** One step after the other, on this thread, and none more than asked for. */
    private class Steps : CoroutineDispatcher() {
        private val waiting = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            waiting += block
        }

        fun runUntil(done: () -> Boolean) {
            while (!done()) (waiting.removeFirstOrNull() ?: return).run()
        }
    }

    private fun saved(
        journal: Journal,
        world: World,
        revealed: Int,
    ): ByteArray {
        val evening =
            CurrentEpisode(
                key = world.episode,
                contentHash = pack.header.contentHash,
                structureHash = pack.header.structureHash,
                journal = journal,
                director = DirectorSnapshot(revealed = revealed, locked = false),
                opIndex = world.cursor.pc,
                totalOps = pack.ops.size,
            )
        return SaveCodec.encode(SaveFile(title.manifest.id, title.manifest.version, current = evening))
    }

    private object Still : WallClock {
        override fun monotonicMs(): Long = 0L

        override fun epochMs(): Long = 0L
    }

    private inner class Shop : PackSource {
        override suspend fun titles() = listOf(title.manifest.id)

        override suspend fun title(id: TitleId) = Outcome.Ok(title)

        override suspend fun episode(key: EpisodeKey) = Outcome.Ok(pack)

        override fun openAsset(
            title: TitleId,
            asset: AssetId,
        ): Outcome<InputStream> = error("The record asks for no picture")
    }
}

/** The folder of a save, in memory. */
internal class Shelf(
    private val files: MutableMap<String, ByteArray>,
) : FileSpace {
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
    ): Boolean = files.remove(from)?.let { files[to] = it } != null

    override fun delete(name: String) {
        files.remove(name)
    }

    override fun list(): PersistentList<String> = files.keys.sorted().toPersistentList()
}

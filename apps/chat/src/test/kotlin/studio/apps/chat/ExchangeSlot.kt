package studio.apps.chat

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** Real atomic save, codec and loader, with a fresh virtual disk for each attempt. */
internal class ExchangeSlot(
    private val book: TitlePack,
    private val episode: EpisodePack,
) : AutoCloseable,
    PackSource {
    constructor(plan: ExchangePlan) : this(plan.title, plan.pack)

    private val disk = AtomicStore(ExchangeDisk())
    val timer =
        VirtualDirector(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, this, { disk }, clock, queue, queue, debug = true)
            },
            { MutableStateFlow(Unit) },
        )

    override suspend fun titles() = listOf(book.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(book.also { check(it.manifest.id == id) })

    override suspend fun episode(key: EpisodeKey) =
        Outcome.Ok(episode.also { check(it.header.episode == key.episode) })

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("No media on the opening controls")

    fun open(): TitleSession {
        var next: TitleSession? = null
        timer.scope.launch { next = timer.director.open(book.manifest.id).getOrNull() }
        timer.advance(NOW)
        return checkNotNull(next)
    }

    fun committed(session: TitleSession): List<Input> {
        var saved = false
        timer.scope.launch { saved = session.flush() }
        timer.advance(NOW)
        check(saved) { "The mounted action was not saved" }
        val file = checkNotNull(disk.load().getOrNull())
        return checkNotNull(file.current).journal.inputs
    }

    fun release(session: TitleSession) {
        session.intent(Intent.Close)
        timer.advance(NOW)
        check(session.state.value.status == SessionStatus.CLOSED)
    }

    override fun close() = timer.close()

    private companion object {
        const val NOW = 0L
    }
}

private class ExchangeDisk : FileSpace {
    private val slots = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = slots[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        slots[name] = bytes.copyOf()
    }

    override fun sync(name: String) = check(name in slots)

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        slots[to] = slots.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        slots.remove(name)
    }

    override fun list() = slots.keys.toPersistentList()
}

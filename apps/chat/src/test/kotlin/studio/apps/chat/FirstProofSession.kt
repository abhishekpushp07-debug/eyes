package studio.apps.chat

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.apps.evidence.picker.ProofPin
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.Pins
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
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal typealias ProofTime = VirtualDirector<Loader, Unit>

/** Fresh saves ensure each branch starts at the same point. Debug access is limited to the world hash. */
internal fun ProofPacks.play(run: ProofTime.(TitleSession) -> Unit) {
    val time =
        ProofTime(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, this, { AtomicStore(ProofSave()) }, clock, queue, queue, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    time.use {
        lateinit var session: TitleSession
        time.scope.launch { session = checkNotNull(time.director.open(title.manifest.id).getOrNull()) }
        time.advance(START_MS)
        try {
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            time.settle(session)
            time.run(session)
        } finally {
            session.intent(Intent.Close)
            time.advanceUntilIdle()
            check(session.state.value.status == SessionStatus.CLOSED)
        }
    }
}

internal fun ProofTime.settle(host: TitleSession) {
    repeat(MAX_INTERRUPTS) {
        advanceUntilIdle()
        val state = host.state.value
        check(state.lastRejection == null && state.status != SessionStatus.FAULTED)
        val d = state.director
        when {
            state.status == SessionStatus.EPISODE_ENDED -> return
            d.locked -> host.intent(Intent.Unlock(d.notices.lastOrNull()))
            d.mode == DirectorMode.WAITING_FOCUS -> host.intent(Intent.Focus(d.notices.last().context))
            d.mode == DirectorMode.IDLE -> return
            else -> error("Unsettled session")
        }
    }
    error("Too many interruptions")
}

internal class ProofPacks : PackSource {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    val episode = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e01.pack")).getOrNull())

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId): Outcome<TitlePack> {
        check(id == title.manifest.id)
        return Outcome.Ok(title)
    }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        check(key.title == title.manifest.id && key.episode == episode.header.episode)
        return Outcome.Ok(episode)
    }

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("No media requested by a choice")
}

private class ProofSave : FileSpace {
    private val data = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = data[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        data[name] = bytes.copyOf()
    }

    override fun sync(name: String) = check(name in data)

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        data[to] = data.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        data.remove(name)
    }

    override fun list() = data.keys.toPersistentList()
}

private const val MAX_INTERRUPTS = 120

private const val START_MS = 0L

internal fun ProofPacks.visiblePins(
    pins: Pins,
    thread: ThreadId,
    index: Int,
): List<ProofPin> {
    val held =
        pins.held.map { id ->
            val def = episode.pins.single { it.id == id }
            ProofPin(id.value, def.title, thread.value, def.description)
        }
    val saved =
        pins.saved.map {
            ProofPin(Input.Present(index, it).pin.value, "Saved", it.thread.value, player = true)
        }
    return (held + saved).asReversed()
}

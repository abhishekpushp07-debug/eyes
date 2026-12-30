package studio.surfaces

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** The real loader and private save store share virtual time. Only the oracle sees unrevealed state. */
internal class ToolSession private constructor(
    private val packs: ToolPacks,
    private val storage: ToolStorage = ToolStorage(),
) : AutoCloseable {
    constructor(fixture: (EpisodePack) -> EpisodePack = { it }) : this(ToolPacks(fixture))

    /** Two of these with one [storage] are the same phone before and after a new start of the app. */
    constructor(fixture: (EpisodePack) -> EpisodePack, storage: ToolStorage) : this(ToolPacks(fixture), storage)

    constructor(id: String) : this(ToolPacks({ it }, id))

    val title = packs.title
    var pack = packs.pack
        private set
    var step = Vm.run(pack, World.start(title, pack))
        private set
    val index get() = (step.block as Block.NeedsChoice).interaction
    val choice: InteractionDef get() = pack.interactions[index]
    val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, packs, { AtomicStore(storage) }, clock, dispatcher, dispatcher, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    val session: TitleSession
    val state get() = session.state.value

    init {
        var opened: TitleSession? = null
        time.scope.launch { opened = time.director.open(title.manifest.id).getOrNull() }
        time.advance(INITIAL_TICK)
        session = checkNotNull(opened)
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        settle()
    }

    fun nextEpisode() {
        val carry = checkNotNull(step.world.result).carry
        val next = pack.header.episode.inc()
        pack = packs.read(next)
        step = Vm.run(pack, World.start(title, pack, carry))
        session.intent(Intent.StartEpisode(next))
        time.advance(INITIAL_TICK)
        session.intent(Intent.Unlock())
        settle()
    }

    /** The story is in the middle of something while [he] acts, and listens again after it. */
    fun busy(he: () -> Unit) {
        session.intent(Intent.Pause)
        time.advanceUntilIdle()
        check(state.decisionContext == null)
        he()
        session.intent(Intent.Resume)
        time.advanceUntilIdle()
    }

    fun play(
        input: Input,
        dispatch: () -> Unit = { session.intent(Intent.Play(input)) },
    ) {
        val before = state.committedInputs
        val next = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        dispatch()
        step = next
        settle()
        check(state.committedInputs == before.inc())
    }

    fun verify() {
        check(state.lastRejection == null && state.status != SessionStatus.FAULTED)
        check(session.debugHash() == WorldHash.of(step.world))
    }

    fun settle() {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val director = state.director
            val idle = !director.locked && director.mode == DirectorMode.IDLE
            when {
                state.status == SessionStatus.EPISODE_ENDED || idle -> {
                    verify()
                    return
                }

                director.locked -> {
                    session.intent(Intent.Unlock(director.notices.lastOrNull()))
                }

                director.mode == DirectorMode.WAITING_FOCUS -> {
                    session.intent(Intent.Focus(director.notices.last().context))
                }

                else -> {
                    error("A tool failed to reach the next reveal boundary")
                }
            }
        }
        error("The reveal queue did not settle")
    }

    override fun close() {
        time.use {
            session.intent(Intent.Close)
            it.advanceUntilIdle()
            check(state.status == SessionStatus.CLOSED)
        }
    }

    private companion object {
        const val INITIAL_TICK = 0L
        const val LIMIT = 256
    }
}

private class ToolPacks(
    fixture: (EpisodePack) -> EpisodePack,
    id: String = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first(),
) : PackSource {
    private val root = "build/titles/$id"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    val pack = fixture(checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e01.pack")).getOrNull()))

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title.also { check(id == it.manifest.id) })

    fun read(number: Int): EpisodePack {
        if (number == pack.header.episode) return pack
        val name = number.toString().padStart(DIGITS, '0')
        return checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e$name.pack")).getOrNull())
    }

    override suspend fun episode(key: EpisodeKey) =
        Outcome.Ok(
            read(key.episode).also {
                check(key == EpisodeKey(it.header.title, it.header.season, it.header.episode))
            },
        )

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("Tool selections do not require raw assets")

    private companion object {
        const val DIGITS = 2
    }
}

internal class ToolStorage : FileSpace {
    private val bytes = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = bytes[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        this.bytes[name] = bytes.copyOf()
    }

    override fun sync(name: String) {
        check(name in bytes)
    }

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        bytes[to] = bytes.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        bytes.remove(name)
    }

    override fun list() = bytes.keys.sorted().toPersistentList()
}

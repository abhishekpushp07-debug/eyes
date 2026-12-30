package studio.apps.casefile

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
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/**
 * The compiled fixture of this phase, played by the real loader. The machine beside it says what brought each paper. Each
 * evening is [whole], or the first one stands at its first question. What lies [elsewhere] is on a second phone, which he
 * never has in his hand.
 */
internal class PlayedSeason(
    whole: Boolean = true,
    elsewhere: Set<ThreadId> = emptySet(),
) : AutoCloseable {
    sealed interface Place

    /** A line in a conversation, by its evening and its row there. */
    data class Line(
        val episode: Int,
        val thread: ThreadId,
        val row: Int,
    ) : Place

    data class Inside(
        val app: AppId,
    ) : Place

    private val packs = Packs(elsewhere)
    val tonight get() = pack.header.episode
    val evenings = FIRST..LAST
    private var pack = packs.read(FIRST)
    private var step = Vm.run(pack, World.start(packs.title, pack))
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, packs, { AtomicStore(Memory()) }, clock, dispatcher, dispatcher, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    private var here: Place? = null

    /** What somebody wrote or sent just before each paper, or the app it lay in. What he finds in a room was brought by nobody. */
    val brought = mutableMapOf<PinId, Place?>()
    val title: TitlePack = packs.title
    val session: TitleSession

    init {
        var opened: TitleSession? = null
        time.scope.launch { opened = time.director.open(title.manifest.id).getOrNull() }
        time.advance(AT_ONCE)
        session = checkNotNull(opened)
        session.intent(Intent.SetPace(Pace.INSTANT))
        settle()
        note(step)
        if (whole) finish()
    }

    fun next() {
        val carry = checkNotNull(step.world.result).carry
        pack = packs.read(pack.header.episode.inc())
        here = null
        step = Vm.run(pack, World.start(title, pack, carry))
        session.intent(Intent.StartEpisode(pack.header.episode))
        time.advance(AT_ONCE)
        settle()
        note(step)
        finish()
    }

    fun <T> ask(question: suspend TitleSession.() -> T): T {
        var answer: Result<T>? = null
        time.scope.launch { answer = Result.success(session.question()) }
        time.advanceUntilIdle()
        return checkNotNull(answer).getOrThrow()
    }

    /** Plays the evening to its end. */
    fun finish() {
        while (step.block != Block.Ended) {
            val input = input()
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
            session.intent(Intent.Play(input))
            settle()
            note(step)
        }
    }

    private fun input(): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val index = pending.optional.firstOrNull() ?: (step.block as Block.NeedsChoice).interaction
        val options = pack.interactions[index].options
        return Input.Choose(index, options.indexOfFirst { it.result == ChoiceResult.RIGHT }.coerceAtLeast(ONLY))
    }

    private fun note(step: Step) {
        for (emit in step.emits) {
            when (emit) {
                is Emit.ContextEntered -> {
                    here = (emit.context as? OpContext.InApp)?.let { Inside(it.id) }
                }

                is Emit.ItemAdded -> {
                    line(emit)?.let { here = it }
                }

                is Emit.PinGranted -> {
                    brought.putIfAbsent(emit.pin, here)
                }

                else -> {}
            }
        }
    }

    private fun line(added: Emit.ItemAdded): Line? {
        val chat = (added.context as? OpContext.InThread)?.id ?: return null
        val somebody =
            added.item is Item.Bubble || (added.item as? Item.Pill)?.event?.fields?.containsKey("who") == true
        return Line(tonight, chat, added.item.seq).takeIf { somebody }
    }

    private fun settle() {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val state = session.state.value
            check(state.lastRejection == null) { "${state.lastRejection}" }
            val director = state.director
            when {
                state.status == SessionStatus.EPISODE_ENDED -> {
                    return
                }

                director.locked -> {
                    session.intent(Intent.Unlock(director.notices.lastOrNull()))
                }

                director.mode == DirectorMode.WAITING_FOCUS -> {
                    session.intent(
                        Intent.Focus(director.notices.last().context),
                    )
                }

                state.status == SessionStatus.EPISODE_ENDED || director.mode == DirectorMode.IDLE -> {
                    return
                }
            }
        }
        error("The evening did not come to rest: ${session.state.value.director}")
    }

    override fun close() {
        time.use {
            session.intent(Intent.Close)
            it.advanceUntilIdle()
        }
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 4
        const val ONLY = 0
        const val AT_ONCE = 0L
        const val LIMIT = 256
    }
}

private class Packs(
    private val elsewhere: Set<ThreadId>,
) : PackSource {
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$ROOT/title.pack")).getOrNull()).onTwoPhones()

    fun read(number: Int): EpisodePack {
        val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$ROOT/s1/e0$number.pack")).getOrNull())
        if (elsewhere.isEmpty()) return pack
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("here"), ContactId("here")))
        return pack.withTables(pack.tables + (PhoneTurns.TABLE.name to turns))
    }

    private fun TitlePack.onTwoPhones(): TitlePack {
        if (elsewhere.isEmpty()) return this
        val (there, here) = cast.threads.map { it.id }.partition { it in elsewhere }
        val devices =
            listOf("here" to here, "there" to there).map { (id, chats) ->
                Device(PhoneId(id), ContactId(id), chats)
            }
        return copy(tables = tables + (PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))))
    }

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey) = Outcome.Ok(read(key.episode))

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("No picture is asked for")

    private companion object {
        const val ROOT = "build/titles/p72"
    }
}

private class Memory : FileSpace {
    private val bytes = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = bytes[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        this.bytes[name] = bytes.copyOf()
    }

    override fun sync(name: String) = check(name in bytes)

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

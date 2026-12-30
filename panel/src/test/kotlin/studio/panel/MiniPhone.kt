package studio.panel

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.save.AtomicStore
import studio.engine.session.FileSpace
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
import studio.testkit.Fixtures
import java.io.InputStream

internal const val HOUR_MS = 3_600_000L
private const val DAY_MS = 24 * HOUR_MS
private const val EVENING = 21 * HOUR_MS
private const val NUMBER_SIGNS = 2
private const val MOST_STEPS = 200
private const val RIGHT_ONE = 0
private const val A_MOMENT = 2

/** The compiled practice title, exactly as the compiler wrote it. */
internal object MiniTitle : PackSource {
    val id = TitleId("mini")
    val pack: TitlePack = PackReader.readTitle(Fixtures.bytes("build/titles/mini/title.pack"), id).value()

    fun script(at: EpisodeKey): EpisodePack {
        val number = at.episode.toString().padStart(NUMBER_SIGNS, '0')
        val bytes = Fixtures.bytes("build/titles/mini/${at.season.value}/e$number.pack")
        return PackReader.read(bytes, PackExpectation(id, at.season, at.episode, pack.cast, pack.release)).value()
    }

    override suspend fun titles(): List<TitleId> = listOf(id)

    override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(pack)

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(script(key))

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = error("No pictures here")

    private fun <T : Any> Outcome<T>.value(): T = checkNotNull(getOrNull()) { toString() }
}

internal class MemoryFiles : FileSpace {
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
    ): Boolean = files.remove(from)?.let { files[to] = it } != null

    override fun delete(name: String) {
        files.remove(name)
    }

    override fun list(): PersistentList<String> = files.keys.toPersistentList()

    /** Every byte that lies there, in a form that can be compared. */
    fun all(): Map<String, List<Byte>> = files.mapValues { it.value.toList() }

    fun takeBack(older: MemoryFiles) {
        files.clear()
        files.putAll(older.files)
    }
}

/** What stays on the phone when the app dies: the save, the panel file and the open end of a pause. */
internal class Kept {
    val save = MemoryFiles()
    val records = mutableListOf<PanelRecord>()
    var pause: PanelPause? = null
    var hour: Long = EVENING
}

/** The same episode, but only the first answer to one question is right. As a rule a wrong one leaves it open. */
internal fun EpisodePack.asksAgain(
    question: Int,
    resolve: Resolution = Resolution.RETRY,
) = asks(question, resolve) { if (it == RIGHT_ONE) ChoiceResult.RIGHT else ChoiceResult.WRONG }

internal fun EpisodePack.anyAnswerIsRight(
    question: Int,
    resolve: Resolution,
) = asks(question, resolve) { ChoiceResult.RIGHT }

private fun EpisodePack.asks(
    question: Int,
    resolve: Resolution,
    result: (Int) -> ChoiceResult,
): EpisodePack {
    val old = interactions[question]
    val options =
        old.options.mapIndexed { at, it ->
            OptionDef(it.label, it.say, result(at), it.pins, it.targets, it.flags, it.meters, it.outcome, it.glyph)
        }
    val new = InteractionDef(old.present, old.tool, resolve, old.prompt, old.anchor, options, old.closesAt)
    return with(interactions = interactions.mapIndexed { at, it -> if (at == question) new else it })
}

/** The same episode, but the answer to one question is put away unread until the envelope opens. */
internal fun EpisodePack.sealed(question: Int): EpisodePack {
    val seal = CaseTable.Seal("gate", question, listOf(Mark.Reached(header.episode, ops.lastIndex)))
    return withTables(mapOf(CaseTable.TABLE.name to CaseTable.TABLE.encode(CaseTable(listOf(seal)))))
}

/** The same episode, but nobody waits longer than a moment for the answer to one question. */
internal fun EpisodePack.waitsBriefly(
    question: Int,
    onTimeout: Int?,
): EpisodePack {
    val line = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
    val fields = mapOf("deadline" to A_MOMENT, "onTimeout" to onTimeout)
    val hurry = fields.filterValues { it != null }.mapValues { JsonPrimitive(it.value) }
    return with(direction = direction + ("choice.$line" to JsonObject(hurry)))
}

internal fun EpisodePack.with(
    ops: List<Op> = this.ops,
    interactions: List<InteractionDef> = this.interactions,
    direction: Map<String, JsonObject> = this.direction,
) = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages)

/** One start of the app: the real engine with its save, a virtual clock, and the watch beside it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class MiniPhone(
    private val kept: Kept,
    clocks: TimePolicy = TimePolicy.Standard,
    private val change: (EpisodePack) -> EpisodePack = { it },
) : AutoCloseable {
    private val title =
        object : PackSource by MiniTitle {
            override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(script(key))
        }
    private val scheduler = TestCoroutineScheduler()
    private val dispatcher = StandardTestDispatcher(scheduler)
    private val scope = CoroutineScope(dispatcher)
    private val started = kept.hour
    private val epochMs: Long get() = started + scheduler.currentTime
    private val clock =
        object : WallClock {
            override fun monotonicMs(): Long = scheduler.currentTime

            override fun epochMs(): Long = this@MiniPhone.epochMs
        }
    private val session: TitleSession
    val state: SessionState get() = session.state.value

    /** Every picture that stood on his screen, the first moment of an evening too. */
    val seen = mutableListOf<SessionState>()
    val watch: PanelWatch =
        PanelWatch(
            kept.records.toList(),
            ShownLine(::script),
            { PanelNow(PanelDay((epochMs / DAY_MS).toInt()), epochMs) },
            kept.records::add,
        )

    init {
        val loader = Loader(scope, title, { AtomicStore(kept.save) }, clock, dispatcher, dispatcher)
        val opened = scope.async { loader.open(MiniTitle.id) }
        settle()
        session = opened.getCompleted().let { checkNotNull(it.getOrNull()) { "$it" } }
        val eager = UnconfinedTestDispatcher(scheduler)
        scope.launch(eager) { session.state.collect(watch::see) }
        scope.launch(eager) { session.state.collect(seen::add) }
        scope.launch(eager) { session.cues.collect { watch.hear(it.id) } }
        kept.pause?.let(watch::back)
        kept.pause = null
        session.setTimePolicy(clocks)
        act(Intent.Resume)
        act(Intent.SetPace(Pace.FAST))
        act(Intent.DismissRecap(state.playback))
        follow()
    }

    fun play(input: Input) {
        act(Intent.Play(input))
        check(state.lastRejection == null) { "$input ${state.lastRejection}" }
        follow()
    }

    fun act(intent: Intent) {
        session.intent(intent)
        settle()
    }

    /** Reads everything that comes until he has to do something. Lines he only has to send are sent. */
    fun follow() {
        repeat(MOST_STEPS) {
            val screen = state.director
            val notice = screen.notices.lastOrNull()
            when {
                state.status == SessionStatus.EPISODE_ENDED -> return
                screen.locked -> act(Intent.Unlock(notice))
                screen.mode == DirectorMode.WAITING_FOCUS && notice != null -> act(Intent.Focus(notice.context))
                screen.ready != null -> act(Intent.Play(Input.Send))
                else -> return
            }
        }
        error("The story never comes to rest: ${state.director}")
    }

    /** Puts the phone away, and the system ends the app some time later. */
    fun leaveFor(hours: Long) {
        kept.pause = watch.leave(kept.pause)
        act(Intent.Pause)
        kept.hour = epochMs + hours * HOUR_MS
        close()
    }

    private fun script(at: EpisodeKey) = change(MiniTitle.script(at))

    private fun settle() = scheduler.advanceUntilIdle()

    override fun close() {
        act(Intent.Close)
        scope.cancel()
        settle()
    }
}

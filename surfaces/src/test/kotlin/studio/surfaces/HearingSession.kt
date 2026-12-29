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
import studio.engine.sitting.SittingReader
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.StoryLine
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal val kit = ContactId("kit")
internal val theo = ContactId("theo")
internal val nell = ContactId("nell")
internal val ada = ContactId("ada")
private val caller = ContactId("caller")

/**
 * A small hearing in dull names, played by the real session. [talk] is what is said in the room, one beat after another.
 * Then the [questions] are asked one after another, so the hearing stands still at the first.
 */
internal class HearingSession(
    talk: List<Op>,
    questions: List<HearingQuestion> = listOf(HearingQuestion(plainQuestion())),
    sitting: (Sitting) -> Sitting = { it },
) : AutoCloseable {
    private val packs = HearingPacks(listOf(Op.Enter(OpContext.InScene)) + talk, questions, sitting)
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, packs, { AtomicStore(HearingStorage()) }, clock, dispatcher, dispatcher, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    val session: TitleSession
    val reader: SittingReader
    val state get() = session.state.value
    val view get() = checkNotNull(reader.view(state))
    val cast get() = packs.title.cast

    init {
        var opened: TitleSession? = null
        time.scope.launch { opened = time.director.open(packs.title.manifest.id).getOrNull() }
        time.advance(NOW)
        session = checkNotNull(opened)
        reader = SittingReader(session)
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        settle()
    }

    fun play(target: Target) {
        session.intent(Intent.Play(Input.Submit(checkNotNull(state.interaction).index, target)))
        settle()
    }

    fun settle() {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val director = state.director
            when {
                director.locked -> {
                    session.intent(Intent.Unlock(director.notices.lastOrNull()))
                }

                director.mode == DirectorMode.WAITING_FOCUS -> {
                    session.intent(
                        Intent.Focus(director.notices.last().context),
                    )
                }

                director.mode == DirectorMode.IDLE -> {
                    return
                }
            }
        }
        error("The room did not settle")
    }

    override fun close() {
        time.use {
            session.intent(Intent.Close)
            it.advanceUntilIdle()
            check(state.status == SessionStatus.CLOSED)
        }
    }

    private companion object {
        const val LIMIT = 64
    }
}

private const val FIRST = 0
private const val NOW = 0L
private const val GO_ON = "Kit: \"Go on.\""
private const val LATER = "10:30"

/** What somebody says in the room, as the writer puts it. */
internal fun spoken(
    words: String,
    time: String,
): Op = Op.Narrate(listOf(words), hearingDay(time))

internal fun hearingLine(pc: Int): StoryLine = StoryLine(base.second.header.season, base.second.header.episode, pc)

internal fun plainQuestion(): InteractionDef {
    val options = listOf(OptionDef("Go on"), OptionDef("Stop"))
    return InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "What now?", null, options)
}

internal fun hearingDay(time: String): StoryInstant =
    StoryInstant(base.second.header.date, checkNotNull(StoryClock.parse(time).getOrNull()))

/** Any compiled title lends its manifest; nothing of its story is used. */
private val base: Pair<TitlePack, EpisodePack> by lazy {
    val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    title to checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e01.pack")).getOrNull())
}

private class HearingPacks(
    talk: List<Op>,
    questions: List<HearingQuestion>,
    change: (Sitting) -> Sitting,
) : PackSource {
    private val ops =
        talk +
            questions.indices.flatMap { ask ->
                if (ask == FIRST) listOf(Op.Ask(ask)) else listOf(spoken(GO_ON, LATER), Op.Ask(ask))
            }
    private val sitting =
        Sitting(
            name = "The van in the yard",
            kind = Sitting.Kind.HEARING,
            from = hearingLine(FIRST),
            until = hearingLine(ops.size),
            seats =
                listOf(
                    Sitting.Seat(kit, "Chair", Sitting.Side.BENCH),
                    Sitting.Seat(theo, "For the yard", Sitting.Side.THEIRS, "T-"),
                    Sitting.Seat(nell, "Keeper of the gate", Sitting.Side.WITNESS),
                    Sitting.Seat(caller, "Witness by telephone", Sitting.Side.WITNESS),
                    Sitting.Seat(ada, "For the driver", Sitting.Side.OURS, "D-"),
                ),
            moves =
                questions.mapIndexedNotNull {
                    ask,
                    question,
                    ->
                    question.move?.let { Sitting.Move(hearingLine(ops.indexOf(Op.Ask(ask))), it) }
                },
            degrees = listOf(Sitting.Degree("end", "Put off to Thursday.")),
        )
    val title =
        base.first.copy(
            cast =
                Cast(
                    listOf(
                        Contact(ada, "Ada", kind = ContactKind.ME),
                        Contact(kit, "Kit"),
                        Contact(theo, "Theo"),
                        Contact(nell, "Nell"),
                        Contact(caller, "+44 001", aliases = listOf("Voice"), kind = ContactKind.UNKNOWN_NUMBER),
                    ),
                    base.first.cast.threads,
                ),
            files = hearingFiles(base.second.header),
        )
    private val pack =
        EpisodePack(
            base.second.header,
            ops + Op.Lock("End", true),
            questions.map { it.def },
            direction =
                hearingPages +
                    questions.withIndex().associate { (ask, question) ->
                        "choice.${ops.indexOf(Op.Ask(ask))}" to
                            question.note
                    },
            tables = mapOf(Sittings.TABLE.name to Sittings.TABLE.encode(mapOf("yard" to change(sitting)))),
        )

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey) = Outcome.Ok(pack)

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("A hearing needs no raw asset")
}

private class HearingStorage : FileSpace {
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

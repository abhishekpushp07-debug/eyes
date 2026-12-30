package studio.surfaces

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal val kit = ContactId("kit")
internal val theo = ContactId("theo")
internal val nell = ContactId("nell")
internal val ada = ContactId("ada")
internal val caller = ContactId("caller")

/**
 * A small hearing in dull names, played by the real session. [talk] is what is said in the room, one beat after another.
 * Then the [questions] are asked one after another, so the hearing stands still at the first. With [texts] the first one is only
 * a window: his phone types these words and sends them by itself, and then the window is over.
 */
internal class HearingSession(
    talk: List<Op>,
    questions: List<HearingQuestion> = listOf(HearingQuestion(plainQuestion())),
    texts: String? = null,
    sitting: (Sitting) -> Sitting = { it },
) : AutoCloseable {
    private val packs = HearingPacks(listOf(Op.Enter(OpContext.InScene)) + talk, questions, texts, sitting)
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                val store = AtomicStore(HearingStorage())
                Loader(scope, packs, { store }, clock, dispatcher, dispatcher, autoSend = texts != null, debug = true)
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
        if (texts == null) settle()
    }

    /** Until his own words stand in the field and wait to be sent, and not a moment longer. */
    fun untilHeWaits() {
        session.intent(Intent.SetPace(Pace.NORMAL))
        repeat(LONGEST) {
            time.advance(MOMENT)
            if (state.director.ready != null) return
            if (state.director.mode == DirectorMode.WAITING_FOCUS) {
                session.intent(
                    Intent.Focus(
                        state.director.notices
                            .last()
                            .context,
                    ),
                )
            }
        }
        error("He never had anything to send: ${state.director}")
    }

    fun advance(ms: Long) = time.advance(ms)

    fun play(target: Target) {
        session.intent(Intent.Play(Input.Submit(checkNotNull(state.interaction).index, target)))
        settle()
    }

    fun choose(option: Int) {
        session.intent(Intent.Play(Input.Choose(checkNotNull(state.interaction).index, option)))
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
        const val LONGEST = 2_000
        const val MOMENT = 16L
    }
}

private const val NOW = 0L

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

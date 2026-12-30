package studio.surfaces

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.paper.StatementReader
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

private val desk = ThreadId("desk")
private const val FIRST = 0

/** Where the officer's question stands in the script. */
private const val ASKED_AT = 2
private const val EPISODE = 1
private const val NOW = 0L

/** Four lines at a lock and key office. The paper wants a day, and the officer wants to hear what he did. */
internal val statementForm =
    Statement(
        at = StoryLine(SeasonId("s1"), EPISODE, ASKED_AT),
        kind = Statement.Kind.STATEMENT,
        clauses =
            listOf(
                Clause("monday", "On Monday I had the key.", slot = "day", says = listOf("day")),
                Clause("tuesday", "On Tuesday I had the key.", slot = "day", says = listOf("day")),
                Clause("opened", "I opened the box.", slot = "deed", says = listOf("deed")),
                Clause("closed", "I left it closed.", slot = "deed", says = listOf("deed")),
                Clause("list", "In it lay the list with all our names.", slot = "thing"),
                Clause("empty", "It was empty.", slot = "thing"),
                Clause("knew", "I knew."),
            ),
        rules = listOf(ClauseRule("Which day was it?", needs = "day")),
        paper =
            Statement.Paper(
                AssetId("form"),
                "Statement",
                kit,
                head = listOf("Lock and key office, desk two"),
                foot = listOf("Read through, true, and signed by my own hand."),
            ),
        pen = true,
    )

/** The office, played by the real session: he is asked for his statement and the story stands still. */
internal class StatementSession(
    form: Statement = statementForm,
    disk: HearingStorage = HearingStorage(),
    asked: Boolean = true,
) : AutoCloseable {
    private var dead = false
    private val packs = StatementPacks(form)
    private val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                val store = AtomicStore(disk)
                Loader(scope, packs, { store }, clock, dispatcher, dispatcher, autoSend = false, debug = true)
            },
            { MutableStateFlow(Unit) },
        )
    val session: TitleSession
    val cast get() = packs.title.cast
    val state get() = session.state.value

    /** What the engine has of his page. */
    val written: List<String>
        get() =
            checkNotNull(StatementReader(session).open(state)).page.lines.map {
                if (it.struck) "~${it.text}" else it.text
            }

    init {
        var opened: TitleSession? = null
        time.scope.launch { opened = time.director.open(packs.title.manifest.id).getOrNull() }
        time.advance(NOW)
        session = checkNotNull(opened)
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(desk)))) {
            session.intent(intent)
            time.advanceUntilIdle()
        }
        check((state.interaction != null) == asked)
    }

    fun settle() = time.advanceUntilIdle()

    fun play(target: Target) {
        session.intent(Intent.Play(Input.Submit(checkNotNull(state.interaction).index, target)))
        settle()
    }

    /** Nobody says goodbye: what is not on the disk by now is gone. */
    fun die() {
        dead = true
        time.close()
    }

    override fun close() {
        if (dead) return
        time.use {
            session.intent(Intent.Close)
            it.advanceUntilIdle()
        }
    }
}

private class StatementPacks(
    form: Statement,
) : PackSource {
    private val chat =
        base.first.cast.threads
            .first()
            .host
    private val people = listOf(Contact(ada, "Ada", kind = ContactKind.ME), Contact(kit, "Kit"))
    val title =
        base.first.copy(
            cast = Cast(people, listOf(ThreadDef(desk, "desk", ThreadKind.CHAT, "Kit", chat, listOf(ada, kit)))),
        )
    private val pack =
        EpisodePack(
            base.second.header,
            listOf(
                Op.Enter(OpContext.InThread(desk)),
                says("Write it down."),
                Op.Ask(FIRST),
                says("You may go."),
                Op.Lock("End", true),
            ),
            listOf(InteractionDef(Presentation.TOOL, "statement", Resolution.RETRY, "Your statement.", null, answers)),
            direction = mapOf(Clauses.TABLE.name to Clauses.TABLE.encode(mapOf("first" to form))),
        )

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey) = Outcome.Ok(pack)

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("A statement needs no raw asset")
}

private val answers =
    listOf(
        OptionDef(
            "With the deed",
            targets = listOf(ClauseTarget(listOf("monday", "opened"), ClauseTerms(needs = listOf(listOf("opened"))))),
            outcome = listOf(says("Thank you.")),
        ),
        OptionDef(
            "Without it",
            result = ChoiceResult.WRONG,
            targets = listOf(ClauseTarget(listOf("monday"), ClauseTerms())),
            outcome = listOf(says("And what did you do?")),
        ),
    )

private fun says(words: String) = Op.Say(kit, Body.Text(words))

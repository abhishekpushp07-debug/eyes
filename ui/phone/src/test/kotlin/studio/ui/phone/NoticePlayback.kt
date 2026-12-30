package studio.ui.phone

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.LexKeys
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.Vocab
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeTarget
import kotlin.coroutines.ContinuationInterceptor

// Fixed title metadata and dates belong to this synthetic test episode.
@Suppress("MagicNumber")
internal class NoticePlayback(
    ops: List<Op>,
    follow: Boolean = false,
    locked: Boolean = false,
    ending: Boolean = false,
) : AutoCloseable {
    private val program = NoticeProgram(ops, follow, ending)
    private val title = program.title
    private val episode = program.episode
    private val step = Vm.run(episode, World.start(title, episode))
    val source = DirectorNotices(title)
    val time =
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, episode, clock, locked = locked) },
            { it.state },
        )
    val director = time.director
    val state: DirectorState get() = director.state.value
    val view: RevealedWorld get() = RevealedWorld(step.world, state.revealed)

    init {
        check(step.block != Block.Faulted)
        director.onStep(step)
        advance()
    }

    fun select(
        through: Map<ThreadId, Long> = emptyMap(),
        dismissed: Set<Long> = emptySet(),
    ): NoticeSelection<NoticeTarget> = source.select(state, source.prefix(view), through, dismissed)

    fun session() = program.session()

    fun advance() = time.advanceUntilIdle()

    override fun close() = time.close()

    companion object {
        val sender = ContactId("peer")
        val player = ContactId("player")
        val app = AppId("chat")
        val chat = OpContext.InThread(ThreadId("direct"))
        val group = OpContext.InThread(ThreadId("group"))
        val sms = OpContext.InThread(ThreadId("text"))

        /** The second question of every episode here wants him to look at something. */
        const val TAPE = "tape"
        const val LOOK = 1
    }
}

/** The lines of a story with calls, and what its bindings say of them. */
internal class Calls(
    val lines: List<ThreadDef> = emptyList(),
    val direction: Map<String, JsonObject> = emptyMap(),
)

// Stable times and ids are fixture inputs shared by direct and session-owned playback.
@Suppress("MagicNumber")
internal class NoticeProgram(
    ops: List<Op>,
    follow: Boolean,
    ending: Boolean = false,
    opening: StoryInstant? = null,
    calls: Calls = Calls(),
    vocab: Vocab = Vocab(tools = mapOf("TAPE" to NoticePlayback.TAPE)),
) {
    private val player = NoticePlayback.player
    private val sender = NoticePlayback.sender
    private val chat = NoticePlayback.chat
    private val group = NoticePlayback.group
    private val app = NoticePlayback.app
    private val id = TitleId("alerts")
    private val attention = if (follow) AttentionMode.FOLLOW else AttentionMode.FREE
    private val manifest =
        TitleManifest(
            id,
            "Alerts",
            1,
            EngineApi.CURRENT,
            seasons =
                listOf(
                    SeasonDef(SeasonId("s1"), "Alerts", listOf(EpisodeRef(EpisodeId("e1"), 1, "alerts.story"))),
                ),
            apps =
                AppDef.defaults + AppDef(AppId("journal"), "external", "Journal"),
            attention = attention,
            vocab = vocab,
        )
    private val contacts = listOf(Contact(player, "You", kind = ContactKind.ME), Contact(sender, "Jo Carter"))
    private val members = contacts.map { it.id }
    private val threads =
        listOf(
            ThreadDef(chat.id, "Jo", ThreadKind.CHAT, "Jo", app, members),
            ThreadDef(group.id, "Work", ThreadKind.GROUP, "Work", app, members),
            ThreadDef(NoticePlayback.sms.id, "Texts", ThreadKind.SMS, "Texts", AppId("messages"), members),
        ) + calls.lines
    private val catalog = CatalogEntry(id, "Alerts", 1, "", null, emptyList(), EngineApi.CURRENT)
    val title =
        TitlePack(
            manifest,
            Cast(contacts, threads),
            mapOf(LexKeys.NOTICE_PHOTO to "Image"),
            catalog,
            emptyMap(),
            emptyMap(),
            false,
        )
    private val header = PackHeader(id, SeasonId("s1"), 1, "Alerts", opening?.date ?: StoryDate(2024, 2, 10), "")
    private val ask =
        InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))

    private val look =
        InteractionDef(
            Presentation.TOOL,
            NoticePlayback.TAPE,
            Resolution.RETRY,
            "TAPE · Where does it stop?",
            null,
            listOf(
                OptionDef("At midnight", outcome = listOf(Op.Say(sender, Body.Text("I knew it.")))),
                OptionDef("Never", result = ChoiceResult.WRONG, outcome = listOf(Op.Say(sender, Body.Text("Go on.")))),
            ),
        )

    // Pause synthetic scripts without requesting focus for the last conversation.
    private val stop =
        when {
            ending -> listOf(Op.Lock("End", true))
            ops.lastOrNull() is Op.Ask -> emptyList()
            else -> listOf(Op.Enter(OpContext.InScene), Op.Ask(0))
        }
    val episode =
        EpisodePack(header, ops + stop + Op.Lock("Final", true), listOf(ask, look), direction = calls.direction)
            .withFirstAuthoredTime(opening?.clock)

    fun session(
        episode: EpisodePack = this.episode,
        title: TitlePack = this.title,
    ): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
}

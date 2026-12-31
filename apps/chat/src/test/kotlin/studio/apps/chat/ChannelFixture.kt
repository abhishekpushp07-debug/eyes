package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.ChannelWords
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

/** Tove asks in her chat. The answer can go there, to Ona's messages or be told to Tove. The player says it in [saidIn]. */
@Suppress("MagicNumber") // One question, so its number is the first.
internal class ChannelFixture(
    private val saidIn: ThreadId = TOVE_CHAT,
    ways: List<Target> = listOf(Target.Thread(TOVE_CHAT), Target.Thread(ONA_TEXTS), ContactTarget(TOVE)),
    private val words: String = WORDS,
    /** Somebody has Tove's account open while she is here, and the player's last message stands in it. */
    private val watched: Boolean = false,
) {
    private val base = ArtworkEpisode()
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val people = listOf(player, Contact(TOVE, "Tove"), Contact(ContactId("ona"), "Ona"))
    val title =
        base.titlePack.copy(
            cast =
                Cast(
                    people,
                    listOf(
                        ThreadDef(TOVE_CHAT, "Tove", ThreadKind.CHAT, "Tove", AppId("chat"), listOf(player.id, TOVE)),
                        ThreadDef(
                            ONA_TEXTS,
                            "Ona",
                            ThreadKind.SMS,
                            "Ona",
                            AppId("sms"),
                            listOf(player.id, people.last().id),
                        ),
                    ),
                ),
        )
    private val options =
        ways.mapIndexed { index, way -> OptionDef("Way", targets = listOf(way), flags = listOf(FlagId("WAY$index"))) }
    private val question =
        InteractionDef(Presentation.TOOL, "channel", Resolution.COMMIT, "Tell her where it is.", null, options)
    private val before =
        listOfNotNull(
            Op.Enter(OpContext.InThread(TOVE_CHAT)),
            Op.Say(TOVE, Body.Text("Where is the spare key?")),
            Op.Say(player.id, Body.Text(WAIT)).takeIf { watched },
        )
    private val watch =
        WatchRule("desk", ContactId("ona"), TOVE, listOf(TOVE_CHAT), WatchWay.LINKED).takeIf { watched }
    val pack =
        EpisodePack(
            base.pack.header,
            before + Op.Ask(0) + Op.Enter(OpContext.InThread(saidIn)) +
                Op.Say(player.id, Body.Text(words)) + Op.Say(player.id, Body.Text(NEXT)) + Op.Lock("Done", true),
            listOf(question),
            direction =
                mapOf(
                    ChannelWords.TABLE.run { name to encode(ChannelWords(mapOf(0 to words))) },
                    WatchTable.TABLE.run { name to encode(WatchTable(listOfNotNull(watch))) },
                ),
        ).withAssets(false, emptyList()).withHashes()

    /** The question is on the screen and the player stands in Tove's chat. */
    fun asked(pace: Pace = Pace.INSTANT): MediaSession =
        started(title, pack, pace).also {
            if (watched && it.director.state.value.interaction == null) it.director.intent(Intent.Play(Input.Send))
            it.advanceUntilIdle()
            checkNotNull(it.director.state.value.interaction) { "The question is not on the screen" }
        }

    companion object {
        val TOVE = ContactId("tove")
        val TOVE_CHAT = ThreadId("tove-chat")
        val ONA_TEXTS = ThreadId("ona-texts")
        const val WORDS = "The spare key is under the third stone."

        /** What he has said last while somebody else reads along. */
        const val WAIT = "Wait."

        /** An ordinary message. Only the player sends it. */
        const val NEXT = "See you on Sunday."
    }
}

/** The phone is unlocked and the player stands in Tove's chat, as far as the story runs without him. */
internal fun started(
    title: TitlePack,
    pack: EpisodePack,
    pace: Pace,
): MediaSession {
    val time: MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    val owner = time.director
    owner.intent(Intent.SetPace(Pace.INSTANT))
    time.advance(NOW)
    val notices = owner.state.value.director.notices
    owner.intent(Intent.Unlock(notices.last()))
    time.advanceUntilIdle()
    owner.intent(Intent.SetPace(pace))
    time.focus(ChannelFixture.TOVE_CHAT)
    return time
}

private const val NOW = 0L

internal fun MediaSession.focus(thread: ThreadId?) {
    director.intent(Intent.Focus(thread?.let(OpContext::InThread)))
    advanceUntilIdle()
}

/** What the player has said in [thread], as far as it is on the screen. */
internal fun MediaSession.said(thread: ThreadId): List<String> =
    director.state.value.view
        .items(OpContext.InThread(thread))
        .filterIsInstance<Item.Bubble>()
        .filter { it.from != ChannelFixture.TOVE }
        .mapNotNull { (it.body as? Body.Text)?.text }

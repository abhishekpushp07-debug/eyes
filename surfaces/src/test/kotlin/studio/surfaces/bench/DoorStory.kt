package studio.surfaces.bench

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundTable
import studio.testkit.VirtualDirector
import studio.ui.phone.glass.Glass
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import kotlin.coroutines.ContinuationInterceptor

/**
 * A chat with two voice notes: "note" has a bench, "plain" has none. Then a choice in the chat, a question
 * for another tool and one for the bench.
 */
@Suppress("MagicNumber")
internal class DoorStory(
    bench: SoundBench,
    /** The phone goes dark after his first answer, and the evening goes on when he unlocks it. */
    private val dark: Boolean = false,
) : AutoCloseable {
    private val me = Contact(ContactId("me"), "B", kind = ContactKind.ME)
    private val sender = Contact(ContactId("sender"), "Kit")
    private val chat = OpContext.InThread(ThreadId("chat"))
    private val manifest =
        TitleManifest(TitleId("sample"), "A", 1, 1, seasons = listOf(SeasonDef(SeasonId("s"), "S", emptyList())))
    private val title =
        TitlePack(
            manifest,
            Cast(
                listOf(me, sender),
                listOf(ThreadDef(chat.id, "Kit", ThreadKind.CHAT, "Kit", AppId("chat"), listOf(me.id, sender.id))),
            ),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )
    val pack =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2024, 1, 1), ""),
            listOfNotNull(
                Op.Enter(chat),
                voice("note"),
                voice("plain"),
                Op.Ask(0),
                Op.Lock("Later", false).takeIf { dark },
                Op.Ask(1).takeUnless { dark },
                Op.Ask(2).takeUnless { dark },
                voice("late").takeIf { dark },
                Op.Lock("End", true),
            ),
            listOf(
                question(Presentation.CARD, null),
                question(Presentation.TOOL, "search"),
                question(Presentation.TOOL, "bench"),
            ),
            direction =
                mapOf(
                    SoundTable.TABLE.name to
                        SoundTable.TABLE.encode(SoundTable(listOf(bench), emptyList())),
                ),
        )
    val time: VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    val session: TitleSession get() = time.director

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(0L)
        session.intent(
            Intent.Unlock(
                session.state.value.director.notices
                    .lastOrNull(),
            ),
        )
        time.advanceUntilIdle()
    }

    private fun voice(note: String) =
        Op.Say(sender.id, Body.Media("voice", seconds = 36, transcript = "Words", assets = listOf(AssetId(note))))

    private fun question(
        present: Presentation,
        tool: String?,
    ) = InteractionDef(present, tool, Resolution.COMMIT, "Which?", null, listOf(OptionDef("A"), OptionDef("B")))

    /** Answers what is asked, and the next question comes. */
    fun answer() {
        val asked = checkNotNull(session.state.value.interaction).index
        session.intent(Intent.Play(Input.Choose(asked, 0)))
        time.advanceUntilIdle()
        check(
            session.state.value.interaction
                ?.index == asked + 1,
        )
    }

    fun target(note: String): VoiceTarget =
        VoiceTarget(
            chat.id,
            session.state.value.view
                .items(chat)
                .filterIsInstance<Item.Bubble>()
                .first { AssetId(note) in (it.body as Body.Media).assets },
            AssetRef(note, "voice", false),
        )

    override fun close() = time.close()
}

/** The player of the chat: it writes down what it is told and stands where the test puts it. */
internal class ChatVoice : AudioSlot {
    val status = MutableStateFlow(VoicePlayback())
    val told = mutableListOf<String>()
    var placeMs = START

    override fun updates(target: VoiceTarget) = status

    override fun positionMs(target: VoiceTarget): Long = if (status.value.selected) placeMs else START

    override fun toggle(
        target: VoiceTarget,
        rate: Float,
    ) {
        val plays = !status.value.playing
        status.value = VoicePlayback(selected = true, playing = plays, rate = rate)
        told += if (plays) "play" else "pause"
    }

    override fun seek(
        target: VoiceTarget,
        positionMs: Long,
    ) {
        placeMs = positionMs
        told += "seek $positionMs"
    }

    override fun speed(
        target: VoiceTarget,
        rate: Float,
    ) = Unit
}

/** The phone sets it when it draws a call over itself. */
internal fun Glass.inFront(called: Boolean) {
    Glass::class.java.methods
        .single { it.name.startsWith("setCalled") }
        .invoke(this, called)
}

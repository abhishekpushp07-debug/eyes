package studio.surfaces.search

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal abstract class ConversationFixture {
    protected val sender = Contact(ContactId("sender"), "A")
    protected val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    protected val chat = ThreadDef(ThreadId("one"), "A", ThreadKind.CHAT, "A", AppId("chat"), listOf(sender.id))
    protected val context = OpContext.InThread(chat.id)
    protected val date = StoryDate(YEAR, ONE, ONE)
    protected val at = StoryInstant(date, StoryClock(MINUTE))

    protected fun title(): TitlePack {
        val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
        val cast = Cast(listOf(player, sender), listOf(chat))
        return TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    }

    protected fun playing(
        title: TitlePack = title(),
        target: String? = null,
    ): VirtualDirector<TitleSession, SessionState> {
        val header = PackHeader(title.manifest.id, SeasonId("s"), ONE, "", date, "")
        val targets = target?.let { listOf(Target.Message(chat.id, it)) }.orEmpty()
        val option = OptionDef("B", targets = targets)
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, listOf(option))
        val ops =
            listOf(
                Op.Enter(context),
                Op.Say(sender.id, Body.Text(TERM), at),
                Op.Say(sender.id, Body.Media("audio", transcript = TERM), at),
                Op.Say(sender.id, Body.Doc(if (target != null) RECEIPT else TERM), at),
                Op.Ask(FIRST),
                Op.Lock("", true),
            )
        return playing(title, EpisodePack(header, ops, listOf(ask)))
    }

    protected fun playing(
        title: TitlePack,
        episode: EpisodePack,
    ): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, time ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, time, dispatcher = dispatcher)
            },
            { it.state },
        ).also(::focus)

    protected fun focus(run: VirtualDirector<TitleSession, SessionState>) {
        run.director.intent(Intent.SetPace(Pace.INSTANT))
        run.director.intent(Intent.Unlock())
        run.director.intent(Intent.Focus(context))
        run.advanceUntilIdle()
    }

    protected companion object {
        const val TERM = "token"
        const val RECEIPT = "receipt"
        private const val YEAR = 2024
        private const val MINUTE = 1275
        private const val ONE = 1
        private const val FIRST = 0
    }
}

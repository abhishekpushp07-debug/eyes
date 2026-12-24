package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.files.RevealedFiles
import studio.engine.search.PhoneSearch
import studio.engine.search.Query
import studio.engine.search.SaveSearch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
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
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

internal class SaveSearchTest {
    private val sender = Contact(ContactId("sender"), "A")
    private val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val chat = ThreadDef(ThreadId("one"), "A", ThreadKind.CHAT, "A", AppId("chat"))
    private val context = OpContext.InThread(chat.id)
    private val cast = Cast(listOf(player, sender), listOf(chat))
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
    private val entry = CatalogEntry.from(manifest)
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", StoryDate(YEAR, ONE, ONE), "")
    private val media = Body.Media("audio", caption = "visible", transcript = "private")
    private val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, listOf(OptionDef("B")))
    private val ops = listOf(Op.Enter(context), Op.Say(sender.id, media), Op.Ask(ZERO), Op.Lock("", true))
    private val episode = EpisodePack(header, ops, listOf(ask))
    private val search = SaveSearch()
    private var files = RevealedFiles.start(title)

    @Test
    fun repeatedMountNeverReusesAcknowledgementsEvenWhenTheActorAndRowAreIdentical() {
        playing().use { run ->
            val state = run.director.state.value
            val seq = state.view.items(context).single().seq
            val first = search.mount(run.director, title) { files }
            check(first.query(Query("visible")).size == ONE)
            check(first.query(Query("private")).isEmpty())
            val delayed = checkNotNull(first.transcript(state, seq))
            val displayed = checkNotNull(first.transcript(state, seq))
            check(displayed() && !displayed())
            check(first.query(Query("private")).single().entry.location.seq == seq.toLong())
            val second = search.mount(run.director, title) { files }
            check(!delayed() && first.query(Query("visible")).isEmpty())
            first.close()
            check(second.query(Query("private")).isEmpty())
            check(second.query(Query("visible")).size == ONE)
            second.close()
            check(second.query(Query("visible")).isEmpty())
        }
    }

    @Test
    fun pauseAndResumeKeepRevealedRowsButInvalidateAnUnfinishedDwell() {
        playing().use { run ->
            val mounted = search.mount(run.director, title) { files }
            val state = run.director.state.value
            val seq = state.view.items(context).single().seq
            check(mounted.transcript(state, seq.inc()) == null)
            val delayed = checkNotNull(mounted.transcript(state, seq))
            run.director.intent(Intent.Pause)
            run.advanceUntilIdle()
            check(mounted.query(Query("visible")).isEmpty())
            run.director.intent(Intent.Resume)
            run.advanceUntilIdle()
            val resumed = run.director.state.value
            check(resumed.view === state.view && resumed !== state)
            check(!delayed() && mounted.transcript(state, seq) == null)
            check(mounted.query(Query("private")).isEmpty())
            check(checkNotNull(mounted.transcript(resumed, seq))())
            run.director.intent(Intent.Focus(null))
            run.advanceUntilIdle()
            check(mounted.transcript(run.director.state.value, seq) == null)
            check(mounted.query(Query("private")).size == ONE)
        }
    }

    @Test
    fun inventoryReplacementAndRewindEachRevokeTheOldDisplay() {
        playing().use { run ->
            val mounted = search.mount(run.director, title) { files }
            val state = run.director.state.value
            val seq = state.view.items(context).single().seq
            val delayed = checkNotNull(mounted.transcript(state, seq))
            check(checkNotNull(mounted.transcript(state, seq))())
            files = RevealedFiles.start(title)
            check(!delayed() && mounted.query(Query("private")).isEmpty())
            val before = checkNotNull(mounted.transcript(state, seq))
            check(checkNotNull(mounted.transcript(state, seq))())
            run.director.intent(Intent.StartEpisode(ONE))
            focus(run)
            check(run.director.state.value.playback != state.playback)
            check(!before() && mounted.query(Query("private")).isEmpty())
            val next = search.mount(run.director, title) { files }
            check(next.query(Query("visible")).single().entry.location.seq == seq.toLong())
            check(next.query(Query("private")).isEmpty())
        }
    }

    @Test
    fun liveSearchRequiresTheEntireTranscriptFromTheCurrentVisibleRow() {
        playing().use { run ->
            val session = run.director
            val before = session.state.value
            val row = before.view.items(context).single() as Item.Bubble
            PhoneSearch(session, title).use { index ->
                check(index.query("private").isEmpty())
                check(!session.transcriptShown(before, row, "••••"))
                check(!session.transcriptShown(before, row, "pri"))
                check(index.query("private").isEmpty())
                session.intent(Intent.Pause)
                run.advanceUntilIdle()
                check(!session.transcriptShown(before, row, "private"))
                check(!session.transcriptShown(session.state.value, row, "private"))
                session.intent(Intent.Resume)
                run.advanceUntilIdle()
                val current = session.state.value
                check(index.query("private").isEmpty())
                check(session.transcriptShown(current, row, "private"))
                check(index.query("private").single().transcript == "private")
                check(index.query("visible").single().transcript == null)
                session.intent(Intent.StartEpisode(ONE))
                focus(run)
                check(!session.transcriptShown(current, row, "private"))
                check(!session.transcriptShown(session.state.value, row, "private"))
                check(index.query("private").isEmpty())
                PhoneSearch(session, title).use { next -> check(next.query("private").isEmpty()) }
            }
        }
    }

    private fun playing(): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, time ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, time, dispatcher = dispatcher)
            },
            { it.state },
        ).also(::focus)

    private fun focus(run: VirtualDirector<TitleSession, SessionState>) {
        run.director.intent(Intent.SetPace(Pace.INSTANT))
        run.director.intent(Intent.Unlock())
        run.director.intent(Intent.Focus(context))
        run.advanceUntilIdle()
        check(run.director.state.value.status == SessionStatus.PLAYING)
    }

    private companion object {
        const val YEAR = 2024
        const val ZERO = 0
        const val ONE = 1
    }
}

package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.search.PhoneSearch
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

    @Test
    fun closingTheReaderInvalidatesItsResultsWithoutForgettingWhatThisPlayerSaw() {
        playing().use { run ->
            val session = run.director
            val state = session.state.value
            val row = state.view.items(context).single() as Item.Bubble
            val first = PhoneSearch(session, title)
            check(first.query("visible").single().seq == row.seq)
            check(first.query("private").isEmpty())
            check(session.transcriptShown(state, row, "private"))
            check(first.query("private").single().seq == row.seq)
            first.close()
            check(first.query("visible").isEmpty() && first.query("private").isEmpty())
            PhoneSearch(session, title).use { reader ->
                check(reader.query("private").single().seq == row.seq)
            }
        }
    }

    @Test
    fun pauseAndResumeKeepRevealedRowsButInvalidateAnUnfinishedDwell() {
        playing().use { run ->
            val session = run.director
            val state = session.state.value
            val row = state.view.items(context).single() as Item.Bubble
            PhoneSearch(session, title).use { reader ->
                check(reader.query("visible").single().seq == row.seq)
                session.intent(Intent.Pause)
                run.advanceUntilIdle()
                check(reader.query("visible").isEmpty())
                session.intent(Intent.Resume)
                run.advanceUntilIdle()
                check(!session.transcriptShown(state, row, "private"))
                check(reader.query("visible").single().seq == row.seq && reader.query("private").isEmpty())
                check(session.transcriptShown(session.state.value, row, "private"))
                session.intent(Intent.Focus(null))
                run.advanceUntilIdle()
                check(!session.transcriptShown(session.state.value, row, "private"))
                check(reader.query("private").single().seq == row.seq)
            }
        }
    }

    @Test
    fun aSecondSaveWithTheSameThreadAndSequenceCannotInheritADisplayReceipt() {
        playing().use { first ->
            val frame = first.director.state.value
            val row = frame.view.items(context).single() as Item.Bubble
            check(first.director.transcriptShown(frame, row, "private"))
            playing().use { next ->
                val session = next.director
                val current = session.state.value
                val other = current.view.items(context).single() as Item.Bubble
                check(other.seq == row.seq)
                check(!session.transcriptShown(frame, row, "private"))
                check(!session.transcriptShown(current, row, "private"))
                PhoneSearch(session, title).use { reader ->
                    check(reader.query("visible").single().seq == row.seq)
                    check(reader.query("private").isEmpty())
                }
            }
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

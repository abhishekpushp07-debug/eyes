package studio.apps.evidence

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.board.visibleBoards
import studio.apps.evidence.picker.PickerSources
import studio.apps.evidence.picker.ProofPin
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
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
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Edit
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

/** One message, kept with its first words and once more after they were changed. */
@Suppress("MagicNumber")
internal class ChangedPinTest {
    private val chat = OpContext.InThread(ThreadId("desk"))
    private val peer = Contact(ContactId("peer"), "Ann")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val date = StoryDate(2028, 1, 1)

    @Test
    fun theBoardAndThePickerSayWhatWasKeptAndWhenItWasChanged() {
        val manifest = TitleManifest(TitleId("board"), "Board", 1, EngineApi.CURRENT, seasons = emptyList())
        val thread = ThreadDef(chat.id, "Desk", ThreadKind.CHAT, "Desk", AppId("chat"), listOf(me.id, peer.id))
        val cast = Cast(listOf(me, peer), listOf(thread))
        val title =
            TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode(title.manifest.id), clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { run ->
            val session = run.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            run.advanceUntilIdle()
            for (seq in 1..2) session.intent(Intent.Play(Input.SavePin(chat.id, seq)))
            run.advanceUntilIdle()
            val words = Words.of("en")
            val board =
                runBlocking {
                    session.selectors
                        .visibleBoards(
                            "One",
                            words,
                            { null },
                        ).first()
                }.newest.reversed()
            assertEquals(listOf("The blue gate", "The red gate"), board.map { it.description })
            val places = listOf("Desk", "Desk · Edited 23:52")
            assertEquals(places, board.map { it.source.label })
            val rows = board.map { ProofPin(it.key, it.title, "Mine", player = true) }
            val picker = PickerSources(session.selectors, runBlocking { session.selectors.pins.first() }, rows, words)
            assertEquals(places, rows.map { picker[it.key]?.source })
        }
    }

    private fun episode(id: TitleId): EpisodePack {
        val change = SysEvent(Edit.EDITED, mapOf("who" to peer.name, Edit.WORDS to "The red gate"))
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(peer.id, Body.Text("The blue gate"), StoryInstant(date, StoryClock(1_430))),
                Op.Sys(change, StoryInstant(date, StoryClock(1_432))),
                Op.Ask(0),
                Op.Lock("End", true),
            )
        val ask = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        return EpisodePack(PackHeader(id, SeasonId("s1"), 1, "One", date, ""), ops, listOf(ask))
    }
}

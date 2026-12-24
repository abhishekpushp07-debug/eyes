package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import studio.engine.director.Pace
import studio.engine.query.NotebookReader
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class NotebookDraftTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val page = fixture.second.pages.first()
    private val count = page.lines.flatten().count { it is PagePart.Blank }
    private val notebook = OpContext.InApp(title.manifest.apps.single { it.kind == "ledger" }.id)
    private val store = AtomicStore(MemoryFileSpace())
    private val draft =
        ViewState.Draft(FIRST, List(count) { index -> page.bank.first().takeIf { index < count / HALF } }.toPersistentList())

    private fun rig(): SaveRig {
        val ops = listOf(Op.Enter(notebook), Op.Page(FIRST), Op.Ask(FIRST), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops, fixture.second.interactions, listOf(page)).withHashes()
        return SaveRig(store, title.manifest.id, SamplePacks { _, _ -> title to pack })
    }

    private fun SaveRig.enter(): TitleSession =
        open().also { session ->
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(notebook))
            time.advanceUntilIdle()
            val current = session.state.value
            assertNotNull(NotebookReader(session, title.manifest).page(current))
        }

    @Test
    fun sessionRestoresHalfAPageFromDiskAndDiscardsTheDraftWhenSigned() {
        rig().use { first ->
            val session = first.enter()
            val current = session.state.value
            val edit = Intent.EditPage(current.playback, draft)
            session.intent(Intent.Route("notebook", null, current.playback))
            session.intent(edit)
            first.time.advanceUntilIdle()
            assertEquals(draft, session.state.value.viewState.draft)
            assertEquals("notebook", session.state.value.viewState.route)
            assertTrue(session.journal.inputs.isEmpty())
            first.close(session)
        }
        rig().use { next ->
            val session = next.enter()
            val active = session.state.value
            assertEquals(draft, active.viewState.draft)
            val words = draft.words.map { it ?: page.bank.last() }
            val fill = Input.Fill(FIRST, words.map(page.bank::indexOf))
            session.playFrom(active, fill) { accepted, _ -> assertTrue(accepted) }
            next.time.advanceUntilIdle()
            assertNull(session.state.value.viewState.draft)
            val reader = NotebookReader(session, title.manifest)
            assertEquals(words, assertNotNull(reader.signed(session.state.value).single().written).toList())
            assertEquals(1, session.journal.inputs.size)
            next.close(session)
        }
    }

    @Test
    fun staleOrInvalidEditsNeverReplaceTheDraft() {
        val json = Json { encodeDefaults = true }
        assertFalse("draft" in json.encodeToString(ViewState.serializer(), ViewState()))
        rig().use { rig ->
            val session = rig.enter()
            val active = session.state.value
            val edit = Intent.EditPage(active.playback, draft)
            session.intent(edit.copy(playback = active.playback.dec()))
            session.intent(edit.copy(draft = draft.copy(page = FIRST.inc())))
            session.intent(edit.copy(draft = draft.copy(words = draft.words.drop(1).toPersistentList())))
            session.intent(edit.copy(draft = draft.copy(words = List(count) { "outside-bank" }.toPersistentList())))
            rig.time.advanceUntilIdle()
            assertNull(session.state.value.viewState.draft)
            rig.close(session)
        }
    }

    private companion object {
        const val FIRST = 0
        const val HALF = 2
    }
}

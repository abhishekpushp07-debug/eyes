package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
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
    private val notebook =
        OpContext.InApp(
            title.manifest.apps
                .single { it.kind == "ledger" }
                .id,
        )
    private val store = AtomicStore(MemoryFileSpace())
    private val draft =
        ViewState.Draft(
            FIRST,
            List(count) { index -> page.bank.first().takeIf { index < count / HALF } }.toPersistentList(),
        )

    private fun rig(
        ops: List<Op> = listOf(Op.Enter(notebook), Op.Page(FIRST), Op.Ask(FIRST), Op.Lock("End", true)),
    ): SaveRig {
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
    fun selectionAloneSurvivesReopeningAndClearsWithoutAStoryInput() {
        val empty = ViewState.Draft(FIRST, List<String?>(count) { null }.toPersistentList())
        val selected = empty.copy(selected = count.dec())
        rig().use { first ->
            val session = first.enter()
            val playback = session.state.value.playback
            session.intent(Intent.EditPage(playback, selected))
            first.time.advanceUntilIdle()
            assertEquals(selected, session.state.value.viewState.draft)
            first.close(session)
        }
        rig().use { next ->
            val session = next.enter()
            val playback = session.state.value.playback
            assertEquals(selected, session.state.value.viewState.draft)
            val filled = selected.copy(words = selected.words.replacingAt(count.dec(), page.bank.first()))
            for (invalid in listOf(filled, empty.copy(selected = FIRST.dec()), empty.copy(selected = count))) {
                session.intent(Intent.EditPage(playback, invalid))
                next.time.advanceUntilIdle()
                assertEquals(selected, session.state.value.viewState.draft)
            }
            session.intent(Intent.EditPage(playback, empty))
            next.time.advanceUntilIdle()
            assertNull(session.state.value.viewState.draft)
            assertTrue(session.journal.inputs.isEmpty())
            next.close(session)
        }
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
            assertEquals(ONE, session.journal.inputs.size)
            next.close(session)
        }
    }

    @Test
    fun restorationDropsForeignDraftsAndKeepsWordsWhenSelectionIsInvalid() {
        rig().use { rig ->
            rig.close(rig.enter())
            val saved = assertNotNull(store.load().getOrNull())

            fun restored(edit: ViewState.Draft): ViewState.Draft? {
                val view = saved.view.copy(player = saved.view.player.copy(draft = edit))
                assertNotNull(store.save(saved.copy(view = view)).getOrNull())
                val session = rig.enter()
                val result = session.state.value.viewState.draft
                rig.close(session)
                return result
            }

            assertNull(restored(draft.copy(page = FIRST.inc())))
            assertNull(restored(draft.copy(words = draft.words.adding(null), selected = count)))
            for (slot in listOf(FIRST.dec(), FIRST, count)) {
                assertEquals(draft, restored(draft.copy(selected = slot)))
            }
        }
    }

    @Test
    fun signedPagesAreSearchableAndCanBeBookmarkedWithoutAStoryInput() {
        rig().use { rig ->
            val session = rig.enter()
            val reader = NotebookReader(session, title.manifest)
            val word = page.bank.first()
            val input = Input.Fill(FIRST, List(count) { FIRST })
            session.playFrom(session.state.value, input) { accepted, _ -> assertTrue(accepted) }
            rig.time.advanceUntilIdle()
            val signed = session.state.value
            val note = reader.signed(signed).single()
            val work =
                rig.time.scope.launch {
                    val found = reader.search(signed, word)
                    assertEquals(note.text, found.single().text)
                    assertEquals(note.written, found.single().bank)
                    assertTrue(reader.setBookmark(signed, note, true))
                    val pinned = session.state.value
                    assertFalse(reader.setBookmark(signed, note, false))
                    assertFalse(reader.setBookmark(pinned, note, true))
                    val bookmark = reader.bookmarks(pinned).single()
                    assertEquals(note.text, bookmark.text)
                    assertEquals(note.written, bookmark.bank)
                    assertTrue(reader.setBookmark(pinned, note, false))
                    assertTrue(reader.bookmarks(session.state.value).isEmpty())
                }
            rig.time.advanceUntilIdle()
            assertTrue(work.isCompleted && !work.isCancelled)
            assertEquals(ONE, session.journal.inputs.size)
            rig.close(session)
        }
    }

    @Test
    fun narrationExcludesOlderRowsOtherPagesStaleFramesAndPendingOutcomes() {
        val ops =
            listOf(
                Op.Enter(notebook),
                Op.Narrate(listOf("Earlier")),
                Op.Page(FIRST),
                Op.Narrate(listOf("First", "Second")),
                Op.Ask(FIRST),
                Op.Narrate(listOf("Unrevealed")),
                Op.Lock("End", true),
            )
        rig(ops).use { rig ->
            val session = rig.enter()
            val reader = NotebookReader(session, title.manifest)
            val before = session.state.value
            val sequence = before.view.revealed
            assertNull(reader.narration(before, FIRST, FIRST))
            session.playFrom(before, Input.Fill(FIRST, List(count) { FIRST })) { ok, _ -> assertTrue(ok) }
            rig.time.advanceUntilIdle()
            val signed = session.state.value
            assertNull(reader.narration(before, FIRST, sequence))
            assertNull(reader.narration(signed, ONE, sequence))
            assertNull(reader.narration(signed, FIRST, signed.view.revealed))
            assertEquals("First\nSecond", reader.narration(signed, FIRST, sequence))
            rig.close(session)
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
            session.intent(edit.copy(draft = draft.copy(words = draft.words.drop(ONE).toPersistentList())))
            session.intent(edit.copy(draft = draft.copy(words = List(count) { "outside-bank" }.toPersistentList())))
            rig.time.advanceUntilIdle()
            assertNull(session.state.value.viewState.draft)
            rig.close(session)
        }
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val HALF = 2
    }
}

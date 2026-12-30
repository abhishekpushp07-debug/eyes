package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.query.NotebookReader
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ScenePageTest {
    private val journal = OpContext.InApp(AppId("journal"))
    private val season = SeasonId("s1")
    private val manifest =
        TitleManifest(
            TitleId("notes"),
            "Notes",
            FIRST,
            EngineApi.CURRENT,
            seasons = listOf(SeasonDef(season, "Notes", listOf(EpisodeRef(EpisodeId("e1"), FIRST, "episode")))),
            apps = listOf(AppDef(journal.id, "ledger", "Journal")),
        )
    private val player = Contact(ContactId("me"), "Player", kind = ContactKind.ME)
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(player), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            mapOf("bay" to "Bay"),
            emptyMap(),
            false,
        )
    private val named = Op.Scene(PlaceId("bay"), listOf("Later"))
    private val narration = Op.Narrate(listOf("Later"))
    private val store = AtomicStore(MemoryFileSpace())

    @Test
    fun narrationGivesTheLastRowItsReadingTimeBeforeOpeningThePhone() = expires(narration, FIRST)

    @Test
    fun namedPlaceAndBeatReleaseThePhoneWithoutAnExtraUnlock() = expires(named, SECOND)

    private fun expires(
        prelude: Op,
        rows: Int,
    ) {
        rig(prelude).use { rig ->
            val session = rig.open()
            rig.time.advance(manifest.pacing.bubbleGapMs * rows)
            val reading = session.state.value.director
            assertEquals(rows, reading.revealed)
            assertNotNull(reading.scene)
            assertEquals(DirectorMode.REVEALING, reading.mode)
            session.intent(Intent.Focus(journal))
            rig.time.advance(
                manifest.pacing.ceilMs
                    .coerceAtLeast(MINIMUM)
                    .dec(),
            )
            assertNotNull(session.state.value.director.scene)
            assertEquals(OpContext.InScene, session.state.value.director.focus)
            rig.time.advance(TICK)
            assertNull(session.state.value.director.scene)
            rig.time.advance(MINUTE)
            rig.openJournal(session)
            rig.sign(session)
        }
    }

    @Test
    fun hurryAfterRestoringTheLastBeatReleasesThePendingPage() {
        rig(named).use { rig ->
            val first = rig.open()
            rig.time.advance(manifest.pacing.bubbleGapMs * SECOND)
            assertNotNull(first.state.value.director.scene)
            rig.close(first)
            val session = rig.open()
            assertNotNull(session.state.value.director.scene)
            session.intent(Intent.Hurry)
            rig.time.advance(NOW)
            rig.openJournal(session)
            rig.sign(session)
        }
    }

    @Test
    fun restoringTheOpenJournalKeepsItsFocusAndHalfWrittenPage() {
        val draft = ViewState.Draft(INDEX, persistentListOf(BLUE, null))
        rig(narration).use { rig ->
            val session = rig.open()
            rig.time.advanceUntilIdle()
            rig.openJournal(session)
            session.intent(Intent.EditPage(session.state.value.playback, draft))
            rig.time.advanceUntilIdle()
            assertEquals(draft, session.state.value.viewState.draft)
            rig.close(session)
        }
        rig(narration).use { rig ->
            val restored = rig.open()
            rig.time.advanceUntilIdle()
            val frame = restored.state.value
            assertEquals(draft, frame.viewState.draft)
            assertNull(frame.director.scene)
            assertEquals(journal, frame.director.focus)
            assertTrue(restored.journal.inputs.isEmpty())
            rig.sign(restored)
        }
    }

    @Test
    fun anExplicitAppAfterNarrationStillWaitsForItsOwnFocus() {
        rig(narration, Op.Enter(journal)).use { rig ->
            val session = rig.open()
            rig.time.advanceUntilIdle()
            val waiting = session.state.value.director
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(journal, waiting.notices.single().context)
            session.intent(Intent.Focus(journal))
            rig.time.advanceUntilIdle()
            rig.sign(session)
        }
    }

    @Test
    fun aBarePageDoesNotInventASceneOrConsumeAStoryInput() {
        rig().use { rig ->
            val session = rig.open()
            rig.time.advanceUntilIdle()
            assertTrue(session.state.value.director.locked)
            session.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            rig.openJournal(session)
            rig.sign(session)
        }
    }

    private fun SaveRig.openJournal(session: TitleSession) {
        val frame = session.state.value
        assertFalse(frame.director.locked)
        assertNull(frame.director.scene)
        assertNull(frame.director.focus)
        assertEquals(DirectorMode.IDLE, frame.director.mode)
        assertTrue(frame.director.notices.isEmpty())
        val reader = NotebookReader(session, manifest)
        assertTrue(reader.badged(frame))
        assertNull(reader.page(frame))
        session.intent(Intent.Focus(journal))
        time.advance(NOW)
        assertEquals(journal, session.state.value.director.focus)
    }

    private fun SaveRig.sign(session: TitleSession) {
        val frame = session.state.value
        assertNotNull(NotebookReader(session, manifest).page(frame))
        assertTrue(session.journal.inputs.isEmpty())
        var accepted = false
        val fill = Input.Fill(INDEX, listOf(INDEX, FIRST))
        session.playFrom(frame, fill) { ok, _ -> accepted = ok }
        time.advanceUntilIdle()
        assertTrue(accepted)
        assertEquals(listOf<Input>(Input.Fill.signed(INDEX, listOf("", ""))), session.journal.inputs)
        assertNull(session.state.value.viewState.draft)
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        close(session)
    }

    private fun rig(vararg before: Op): SaveRig {
        val header = PackHeader(manifest.id, season, FIRST, "Notes", StoryDate(YEAR, FIRST, FIRST), "")
        val lines = listOf(BLUE, RED).map { listOf(PagePart.Blank(it)) }
        val page = PageDef(lines, listOf(BLUE, RED))
        val ops = listOf(Op.Enter(OpContext.InScene)) + before + listOf(Op.Page(INDEX), Op.Lock("End", true))
        val episode = EpisodePack(header, ops, pages = listOf(page)).withHashes()
        return SaveRig(store, manifest.id, SamplePacks { _, _ -> title to episode })
    }

    private companion object {
        const val INDEX = 0
        const val FIRST = 1
        const val SECOND = 2
        const val YEAR = 2026
        const val NOW = 0L
        const val TICK = 1L
        const val MINIMUM = 2_500L
        const val MINUTE = 60_000L
        const val BLUE = "blue"
        const val RED = "red"
    }
}

package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.query.editInfoPin
import studio.engine.query.infoBookmarks
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.kernel.StoryInstant
import studio.script.model.CanonicalJson
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class InfoPinsTest {
    private val title = sample().first
    private val group =
        title.cast.threads
            .first { it.kind == ThreadKind.GROUP }
            .id
    private val context = OpContext.InThread(group)
    private val row = InfoTarget(group, "description")
    private val label = "Visible group introduction"
    private val creator = title.cast.contacts.first()
    private val info = InfoPage(group, creator.id, StoryInstant(NOW), label, emptyList(), emptyList(), FIRST)
    private val created = Op.Sys(SysEvent("group.created", mapOf("who" to creator.name)), StoryInstant(NOW))
    private val prompt = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("OK")))
    private val pack =
        EpisodePack(
            sample().second.header,
            listOf(Op.Enter(context), created, Op.Ask(INDEX), Op.Lock("End", true)),
            listOf(prompt),
            infoPages = listOf(info),
        )

    @Test
    fun aSavedAddressSurvivesReloadAndRequiresTheExactRevealedFrame() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val owner = rig.start()
            val before = owner.state.value
            val journal = owner.journal
            val save =
                rig.time.scope.launch {
                    assertFalse(owner.setInfoPin(before.copy(), row, true))
                    assertFalse(owner.setInfoPin(before, row.copy(row = "event-9"), true))
                    assertTrue(owner.setInfoPin(before, row, true))
                    assertFalse(owner.setInfoPin(before, row, false))
                    assertTrue(owner.savedInfo(before).isEmpty())
                    assertFalse(owner.setInfoPin(owner.state.value, row, true))
                }
            rig.time.advanceUntilIdle()
            assertTrue(save.isCompleted && !save.isCancelled)
            assertEquals(journal, owner.journal)
            val saved = owner.state.value
            assertEquals(listOf(row), saved.viewState.infoPins)
            val encoded = CanonicalJson.encode(ViewState.serializer(), saved.viewState)
            assertFalse(label in encoded.decodeToString())
            rig.close(owner)
            rig.verifyReloadAndRemoval()
        }
    }

    private fun SaveRig.verifyReloadAndRemoval() {
        val restored = start()
        val current = restored.state.value
        assertEquals(row, restored.savedInfo(current).single().first)
        assertEquals(
            label,
            restored
                .savedInfo(current)
                .single()
                .second.page.description,
        )
        val remove = time.scope.launch { assertTrue(restored.setInfoPin(current, row, false)) }
        time.advanceUntilIdle()
        assertTrue(remove.isCompleted && !remove.isCancelled)
        assertTrue(
            restored.state.value.viewState.infoPins
                .isEmpty(),
        )
        close(restored)
    }

    @Test
    fun aHiddenRowAChangedFocusAndTheSharedLimitRejectTheSave() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val owner = rig.start()
            val active = owner.state.value
            val pages = List(CAP) { ViewState.PagePin("s1", INDEX.inc(), it) }.toPersistentList()
            val full = active.copy(viewState = ViewState(ViewState.Player(pagePins = pages)))
            assertNull(full.editInfoPin(row, true))
            assertNull(active.copy(director = active.director.copy(focus = null)).editInfoPin(row, true))
            val view = checkNotNull(active.editInfoPin(row, true))
            val unseen = studio.engine.director.RevealedWorld(active.view.raw, INDEX, pack)
            val hidden = active.copy(view = unseen)
            assertNull(hidden.editInfoPin(row, true))
            assertTrue(hidden.copy(viewState = view).infoBookmarks().isEmpty())
            rig.close(owner)
        }
    }

    private fun SaveRig.start(): TitleSession {
        val session = open()
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(context))
        time.advanceUntilIdle()
        return session
    }

    private companion object {
        const val INDEX = 0
        const val FIRST = 1L
        const val NOW = 0L
        const val CAP = 60
    }
}

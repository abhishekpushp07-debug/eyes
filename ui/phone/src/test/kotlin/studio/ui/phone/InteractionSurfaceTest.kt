package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.interactionSurface
import studio.ui.phone.shell.overlayUnlessInline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class InteractionSurfaceTest {
    private var state = PhoneUiState<String>(locked = false)
    private val inputs = mutableListOf<Input>()
    private var consumed = true

    private fun show(
        type: Presentation,
        dismissible: Boolean = false,
    ) = with(
        InteractionView(
            ASK,
            type,
            null,
            "Pick",
            persistentListOf(OptionView(TRIED, "Old", true), OptionView(AVAILABLE, "New", false)),
            null,
            null,
            dismissible,
            ZERO,
            persistentSetOf(),
        ),
    ) {
        val original = this
        SurfaceRequest("question", original, SurfaceStyle.Sheet, required = false, canPin = true)
            .interactionSurface({ state.overlay }, { state = PhoneReducer.reduce(state, it) }) { view, input ->
                assertSame(original, view)
                inputs.add(input)
                consumed
            }.also { it.present() }
    }

    @Test
    fun notebookOwnsOnlyItsOwnInlineCard() {
        val card =
            InteractionView(
                ASK,
                Presentation.CARD,
                null,
                "Pick",
                persistentListOf(OptionView(AVAILABLE, "New", false)),
                null,
                null,
                false,
                ZERO,
                persistentSetOf(),
            )
        assertNull(card.overlayUnlessInline(card.copy()))
        assertSame(card, card.overlayUnlessInline(null))
        assertSame(card, card.overlayUnlessInline(card.copy(index = ASK.inc())))
        val dialog = card.copy(present = Presentation.DIALOG)
        assertSame(dialog, dialog.overlayUnlessInline(dialog))
    }

    @Test
    fun rejectedPicksStayOpenAndTriesAreIgnored() {
        val sheet = show(Presentation.CARD)
        sheet.dismiss()
        sheet.choose(ZERO)
        sheet.submit(Target.Text("ignored"))
        assertTrue(inputs.isEmpty())
        consumed = false
        sheet.choose(ONE)
        assertNotNull(state.modal)
        val option = Input.Choose(ASK, AVAILABLE)
        assertEquals(listOf<Input>(option), inputs)
        consumed = true
        sheet.choose(ONE)
        sheet.choose(ONE)
        assertEquals(listOf<Input>(option, option), inputs)
        assertNull(state.overlay)
    }

    @Test
    fun leavingAnInstrumentReturnsToTheQuestionWithoutAnsweringOrDismissingIt() {
        for (optional in listOf(false, true)) {
            val sheet = show(Presentation.TOOL, dismissible = optional)
            assertNotNull(state.modal)
            sheet.dismiss()
            sheet.choose(ONE)
            assertNull(state.modal)
            assertTrue(inputs.isEmpty())
        }
        show(Presentation.TOOL).choose(ONE)
        assertEquals(listOf<Input>(Input.Choose(ASK, AVAILABLE)), inputs)
    }

    /** The player opened this card himself. The first time it sets the proof aside, afterwards it only closes. */
    @Test
    fun theCardOfAProofIsNeverAWall() {
        for (left in listOf(false, true)) {
            show(Presentation.PROOF, dismissible = !left).dismiss()
            assertNull(state.modal)
        }
        assertEquals(listOf<Input>(Input.Dismiss(ASK)), inputs)
    }

    @Test
    fun evidenceUsesThePinIdAndToolsUseTypedTargets() {
        val proof = show(Presentation.PROOF)
        val pin = PinId("sample")
        proof.submit(Target.Text("ignored"))
        proof.submit(Target.Pin(pin))
        val tool = show(Presentation.TOOL)
        tool.submit(Target.Pick(ZERO))
        val text = Target.Text("selection")
        tool.submit(text)
        show(Presentation.ACTION, dismissible = true).dismiss()
        assertEquals(listOf<Input>(Input.Present(ASK, pin), Input.Submit(ASK, text), Input.Dismiss(ASK)), inputs)
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val ASK = 3
        const val TRIED = 5
        const val AVAILABLE = 7
    }
}

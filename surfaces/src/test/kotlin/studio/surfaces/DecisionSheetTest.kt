package studio.surfaces

import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DecisionSheetTest {
    private val prompt = DecisionPrompt.parse("Find · Where · when?", setOf("Find"))
    private val rows = mutableListOf(DecisionRow("b", "Two"), DecisionRow("a", "One"))
    private val sheet = DecisionSheet(prompt, rows)
    private val sent = mutableListOf<String>()

    @Test
    fun presentationFieldsCannotDiscloseAnAnswer() {
        fun visible(type: Class<*>): Set<String> =
            type.declaredFields
                .filterNot {
                    java.lang.reflect.Modifier
                        .isStatic(it.modifiers)
                }.map { it.name }
                .toSet()

        assertEquals(setOf("id", "text", "enabled"), visible(DecisionRow::class.java))
        assertEquals(setOf("label", "text"), visible(DecisionPrompt::class.java))
        assertEquals(setOf("prompt", "rows", "host"), visible(MountedCard::class.java))
    }

    @Test
    fun preserveSourceOrderAndStripOnlyKnownPrefixes() {
        rows.clear()
        assertEquals(listOf("b", "a"), sheet.rows.map { it.id })
        assertEquals(DecisionPrompt("Find", "Where · when?"), prompt)
        assertNull(DecisionPrompt.parse("Other · What?", setOf("Find")).label)
        assertNull(DecisionPrompt.parse("Find · ", setOf("Find")).label)
    }

    @Test
    fun dismissBeforeDispatchAndIgnoreDuplicateClicks() {
        assertFalse(sheet.choose("unknown", sent::add))
        assertTrue(
            sheet.choose("a") {
                sent.add(it)
                assertFalse(sheet.visible)
                assertFalse(sheet.choose("b", sent::add))
            },
        )
        assertEquals(listOf("a"), sent)
    }

    @Test
    fun retryDisablesAttemptAndLeavesTheFinalChoiceToThePlayer() {
        assertTrue(sheet.choose("b", sent::add))
        assertFalse(sheet.retry(setOf("a")))
        assertTrue(sheet.retry(setOf("b")))
        assertFalse(sheet.choose("b", sent::add))
        assertEquals(listOf("b"), sent)
        assertTrue(sheet.choose("a", sent::add))
    }
}

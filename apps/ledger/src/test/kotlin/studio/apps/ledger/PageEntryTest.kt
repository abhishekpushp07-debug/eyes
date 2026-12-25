package studio.apps.ledger

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.ledger.page.BankActions
import studio.apps.ledger.page.LedgerPage
import studio.apps.ledger.page.NoteDraft
import studio.apps.ledger.page.PageEntry
import studio.apps.ledger.page.openEntry
import studio.engine.query.NotebookPage
import studio.engine.query.NotebookReader
import studio.engine.vm.Input
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import kotlin.coroutines.Continuation

internal class PageEntryTest {
    @Test
    fun editableWordsUseOriginalIndicesAndDoNotFollowAnotherPage() {
        val draft = NoteDraft()
        draft.save("today", answers)
        check(draft.restore("next").isEmpty())
        val delivered = mutableListOf<Input.Fill>()
        val entry = checkNotNull(ledgerSample.openEntry(chips.first(), draft.restore("today")) { delivered.add(it) })
        repeat(TWICE) {
            entry.commit.press(START)
            entry.commit.advance(HOLD)
        }
        assertEquals(Input.Fill(ledgerSample.number, answers.map(chips::indexOf)), delivered.single())
    }

    @Test
    fun titleTokenMovesToTheEndAndBothTapAndDropKeepItReusable() {
        val unknown = chips.first()
        val entry = checkNotNull(ledgerSample.openEntry(unknown, emptyList()) { error("Unexpected submission") })
        val state = entry.draft
        val targets = mapOf(SECOND to Rect(Offset.Zero, RADIUS))
        val actions = BankActions(targets, { state.write(it) }, state::write)
        assertEquals(chips.drop(TITLE_CHIP_COUNT) + unknown, entry.bank.chips)
        state.select(FIRST)
        actions.tap(unknown)
        actions.release(unknown, Offset(RADIUS, RADIUS))
        assertNull(state.values[SECOND])
        actions.release(unknown, Offset.Zero)
        assertEquals(listOf(unknown, unknown), state.values.take(TWICE))
    }

    @Test
    fun noProjectedPageTypeReturnsAnswersOrScores() {
        val seen = mutableSetOf<Type>()

        fun visit(type: Type) {
            if (!seen.add(type)) return
            when (type) {
                is ParameterizedType -> {
                    visit(type.rawType)
                    type.actualTypeArguments.forEach(::visit)
                }

                is WildcardType -> {
                    type.upperBounds.forEach(::visit)
                    type.lowerBounds.forEach(::visit)
                }

                is Class<*> -> {
                    assertFalse(type.simpleName, type.simpleName in FORBIDDEN)
                    if (!type.name.startsWith("studio.")) return
                    type.declaredMethods.filter { Modifier.isPublic(it.modifiers) }.forEach {
                        assertFalse(it.name, it.name.startsWith("getCorrect"))
                        visit(it.genericReturnType)
                        // The return of a suspend selector is the final Continuation's input.
                        if (it.parameterTypes.lastOrNull() == Continuation::class.java) {
                            visit(it.genericParameterTypes.last())
                        }
                    }
                }
            }
        }
        listOf(NotebookReader::class.java, NotebookPage::class.java, LedgerPage::class.java, PageEntry::class.java)
            .forEach(::visit)
    }

    private companion object {
        val FORBIDDEN = setOf("PageResult", "World", "Blank", "PageDef", "EpisodePack", "PageCommitted")
        const val FIRST = 0
        const val SECOND = 1
        const val TITLE_CHIP_COUNT = 1
        const val RADIUS = 24f
        const val TWICE = 2
        const val START = 0L
        const val HOLD = 600L
    }
}

package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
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
                }

                is Class<*> -> {
                    assertFalse(type.simpleName, type.simpleName in FORBIDDEN)
                    if (!type.name.startsWith("studio.")) return
                    type.declaredMethods.filter { Modifier.isPublic(it.modifiers) }.forEach {
                        assertFalse(it.name, it.name.startsWith("getCorrect"))
                        visit(it.genericReturnType)
                    }
                }
            }
        }
        listOf(NotebookReader::class.java, NotebookPage::class.java, LedgerPage::class.java, PageEntry::class.java)
            .forEach(::visit)
    }

    private companion object {
        val FORBIDDEN = setOf("PageResult", "World", "Blank", "PageDef", "EpisodePack", "PageCommitted")
        const val TWICE = 2
        const val START = 0L
        const val HOLD = 600L
    }
}

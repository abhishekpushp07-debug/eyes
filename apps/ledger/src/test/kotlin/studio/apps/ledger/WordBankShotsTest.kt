package studio.apps.ledger

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.ledger.page.BankActions
import studio.apps.ledger.page.PageActions
import studio.apps.ledger.page.WordBank
import studio.apps.ledger.page.renderDayPage
import studio.apps.ledger.page.renderWordBank

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WordBankShotsTest {
    @Test
    fun selectedGapAndReusableWords() {
        ledgerShot("word-bank") { page, ink ->
            val actions = PageActions(SELECTED, { index, total, _ -> "$index / $total" }, {}, mutableStateMapOf())
            val bank = WordBank(chips, chips.last())
            Column {
                renderDayPage(page, List(page.blanks) { null }.toPersistentList(), ink, actions)
                renderWordBank(bank, ink, BankActions(actions.targets, {}, { _, _ -> }))
            }
        }
    }

    private companion object {
        const val SELECTED = 1
    }
}

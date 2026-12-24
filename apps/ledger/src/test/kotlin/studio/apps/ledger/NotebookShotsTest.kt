package studio.apps.ledger

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.ledger.book.Notebook
import studio.apps.ledger.book.NotebookPage
import studio.apps.ledger.book.renderNotebook
import studio.apps.ledger.page.readPage
import studio.apps.ledger.page.renderDayPage

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NotebookShotsTest {
    @Test
    fun newestPagesAndOneSignedPage() {
        for (config in ledgerProfiles) {
            ledgerShot("notebook-archive", config) { page, ink ->
                val entries = dates.mapIndexed { id, date -> NotebookPage(id.toString(), date, page.runs, answers) }
                renderNotebook(Notebook(entries), ink, {}) {
                    renderDayPage(
                        page,
                        List(page.blanks) { null }.toPersistentList(),
                        ink,
                        null,
                        Modifier.padding(bottom = SPACE.dp),
                    )
                }
            }
        }
        ledgerShot("notebook-read") { page, ink ->
            val saved =
                studio.apps.ledger.page.LedgerPage(
                    page.episode,
                    page.number,
                    dates.last(),
                    page.runs,
                    page.bank,
                )
            readPage(saved, answers, ink, "Saved to the archive", null)
        }
    }

    private companion object {
        val dates = listOf("25 February 2028", "26 February 2028", "27 February 2028")
        const val SPACE = 12
    }
}

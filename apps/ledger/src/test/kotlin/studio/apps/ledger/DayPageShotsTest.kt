package studio.apps.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.ledger.page.LedgerPage
import studio.apps.ledger.page.PageInk
import studio.apps.ledger.page.PageRun
import studio.apps.ledger.page.pageText
import studio.apps.ledger.page.readPage
import studio.apps.ledger.page.renderDayPage
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DayPageShotsTest {
    @Test
    fun ruledPaperKeepsGapsEqualAtLargePrint() {
        pageShot("empty", NONE)
        pageShot("half", answers.size / HALF)
        pageShot("full", answers.size)
    }

    @Test
    fun pageStatesAcrossBothThemesAndLargePrint() {
        for (config in ledgerProfiles) {
            if (config != ledgerProfiles.last()) {
                ledgerShot(
                    "day-empty",
                    config,
                ) { page, ink -> renderDayPage(page, List(page.blanks) { null }.toPersistentList(), ink, null) }
                ledgerShot("day-full", config) { page, ink -> renderDayPage(page, answers, ink, null) }
            }
            ledgerShot("day-signed", config) { page, ink -> readPage(page, answers, ink, "Saved to the archive", null) }
        }
    }

    private fun pageShot(
        name: String,
        filled: Int,
    ) {
        ledgerShot("day-$name") { page, ink ->
            val words = answers.mapIndexed { index, word -> word.takeIf { index < filled } }
            renderDayPage(page, words.toPersistentList(), ink, null)
        }
    }
}

internal val answers = persistentListOf("gate", "clock", "early", "hatch", "receipt", "slot", "desk", "Nell")
internal val chips = answers + listOf("late", "door", "east", "cart", "Kit", "unsure")
internal val ledgerSample =
    LedgerPage(
        EpisodeKey(TitleId("sample"), SeasonId("s1"), FIRST),
        NONE,
        "28 February 2028",
        listOf("The ", " had a ", ". It ran ", ". The ", " had a ", ". The ", " was by the ", ". I called ")
            .flatMapIndexed { index, text -> text.pageText() + PageRun.Blank(index) } + PageRun.Text("."),
        chips,
    )

internal val ledgerProfiles =
    listOf(
        ShotConfig.PhoneTall,
        ShotConfig.PhoneTall.copy(dark = true),
        ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT),
    )

internal fun ledgerShot(
    name: String,
    config: ShotConfig = ledgerProfiles.last(),
    content: @Composable (LedgerPage, PageInk) -> Unit,
) {
    Shot.capture(name, config) {
        StudioTheme(dark = config.dark, reduceMotion = true) {
            val palette = Studio.colors
            val prose = Studio.type.narration.copy(color = palette.onPaper, fontStyle = FontStyle.Italic)
            val ink = PageInk(palette.paper, palette.outline, palette.accent, prose, prose)
            Box(Modifier.fillMaxSize().background(ink.paper).padding(INSET.dp)) { content(ledgerSample, ink) }
        }
    }
}

private const val INSET = 16
private const val NONE = 0
private const val FIRST = 1
private const val HALF = 2

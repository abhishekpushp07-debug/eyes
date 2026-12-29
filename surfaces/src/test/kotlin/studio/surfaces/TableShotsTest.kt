package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.TablePaper
import studio.surfaces.hearing.hearing

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TableShotsTest {
    @Test
    fun aTableWithOnePaper() = everyWay("table-one") { room(papers.take(ONE_PAPER)) }

    @Test
    fun threePapersFanned() = everyWay("table-three") { room(papers) { mark(papers.last().id, MARKED) } }

    @Test
    fun anOpenPaperWithAMark() =
        everyWay("table-open") {
            room(papers) {
                take(ANSWERED)
                mark(papers.last().id, MARKED)
                table.pull(papers.last().id)
            }
        }

    @Test
    fun hindi() = everyWay("table-hindi", HearingWords.HINDI) { room(papers) { table.pull(papers.first().id) } }

    private fun HearingState.mark(
        paper: String,
        line: Int,
    ) = with(table) {
        pull(paper)
        mark(line)
        putBack()
    }

    @Composable
    private fun room(
        papers: List<TablePaper>,
        before: HearingState.() -> Unit = {},
    ) {
        val state =
            remember {
                HearingState(lines.size).apply {
                    table.has(papers)
                    before()
                }
            }
        hearing(
            remember { RecordSheet(TITLE, lines.toPersistentList()) },
            hearingRoom,
            state,
            HearingActs({ _, _ -> }, {}),
        )
    }

    private companion object {
        const val ONE_PAPER = 1
        const val MARKED = 1
        const val ANSWERED = 3
    }
}

internal val papers =
    listOf(
        TablePaper("ticket", "Weighbridge ticket", "One van, 21:12, gross 2,140 kg. Stamped at the yard gate."),
        TablePaper(
            "rules",
            "Rules of the yard, sheet two",
            lines = persistentListOf("The gate is locked at six.", "Keys stay on the hook."),
        ),
        TablePaper(
            "book",
            "Gate book, page forty",
            lines =
                persistentListOf(
                    "20:41 · in, one handcart",
                    "21:12 · in, one van, no name given",
                    "21:30 · gate locked, light off",
                    "Kept by N.",
                ),
        ),
    )

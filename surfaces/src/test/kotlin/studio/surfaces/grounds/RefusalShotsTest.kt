package studio.surfaces.grounds

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RefusalShotsTest {
    @Test
    fun aPaperLiesApart() = look("refusal-strange") { strange(CaseSample.THREE) }

    @Test
    fun amongMany() = look("refusal-many") { strange(Cases.MOST) }

    @Test
    fun theEmptyPlaceComesForward() = look("refusal-missing") { refused(CaseSample.THREE, Cases.Weak.Missing) }

    @Test
    fun theWritersOwnLine() =
        look("refusal-line") {
            val line = "You have shown me a tag and a list. Who saw him at the door, and when?"
            refused(CaseSample.THREE, Cases.Weak.Missing, line)
        }

    @Test
    fun theWritersWaysToSayIt() =
        look("refusal-offers") {
            val ways = listOf("Wick had the second key", "Nobody signed out", "I cannot say who it was")
            CaseSample.table(CaseSample.THREE, stage = Stage.Refused(Cases.Weak.Missing), offers = ways)
        }

    private fun strange(papers: Int): CaseSight = refused(papers, Cases.Weak.Foreign(CaseSample.papers[MEANT].target))

    private fun refused(
        papers: Int,
        weak: Cases.Weak,
        line: String? = null,
    ): CaseSight = CaseSample.table(papers, stage = Stage.Refused(weak, line))

    private fun look(
        name: String,
        sight: () -> CaseSight,
    ) = CaseSample.look(name) { CaseTable(sight(), CaseHands(), CaseSample.pictures) }

    private companion object {
        const val MEANT = 1
    }
}

package studio.surfaces.grounds

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CaseTableShotsTest {
    @Test
    fun nothingLaid() = look("case-empty") { CaseSample.table() }

    @Test
    fun threeLaid() = look("case-three") { CaseSample.table(papers = CaseSample.THREE) }

    @Test
    fun eightLaid() = look("case-eight") { CaseSample.table(papers = Cases.MOST) }

    @Test
    fun severalSentences() = look("case-sentences") { CaseSample.table(sentences = CaseSample.sentences) }

    @Test
    fun closing() {
        Shot.matrix("case-closed", scales = listOf(NORMAL), devices = listOf(ShotConfig.PhoneSmall)) {
            CaseSample.Words("en") {
                CaseTable(CaseSample.table(papers = CaseSample.THREE), CaseHands(), CaseSample.pictures, { CLOSED })
            }
        }
    }

    private fun look(
        name: String,
        sight: () -> CaseSight,
    ) {
        for ((language, scale) in listOf("en" to NORMAL, "hi" to ShotConfig.ACCESSIBLE_FONT)) {
            Shot.matrix("$name-$language", scales = listOf(scale), devices = listOf(ShotConfig.PhoneSmall)) {
                CaseSample.Words(language) { CaseTable(sight(), CaseHands(), CaseSample.pictures) }
            }
        }
    }

    private companion object {
        const val NORMAL = 1f
    }
}

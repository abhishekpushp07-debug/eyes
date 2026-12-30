package studio.surfaces

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.statement.Signature
import studio.surfaces.statement.StatementActs
import studio.surfaces.statement.StatementSheet
import studio.surfaces.statement.signatureLine
import studio.surfaces.statement.statementDesk
import studio.surfaces.statement.statementLook
import studio.surfaces.statement.statementPage

/** The foot of the page: asked back by the paper, with half a name on it, and signed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SignatureShotsTest {
    @Test
    fun refused() =
        everyWay("signature-refused") {
            val sheet = struckPage.copy(open = EMPTY, notes = persistentMapOf(EMPTY to WHICH, NOWHERE to WHO))
            statementDesk(sheet, choice(EMPTY, "I put it back before eight."), true, StatementActs(), Signature(NAME))
        }

    @Test
    fun waiting() = everyWay("signature-waits") { foot(Signature(NAME, ready = true)) }

    @Test
    fun halfSigned() = everyWay("signature-half") { foot(Signature(NAME, ready = true), HALF) }

    @Test
    fun signed() = everyWay("signature-signed") { foot(Signature(NAME, ready = true, time = "21:40")) }

    @Test
    fun hindi() =
        everyWay("signature-hindi", HearingWords.HINDI) {
            foot(Signature("रुक्मिणी चतुर्वेदी", ready = true), sheet = hindiPage.copy(open = null))
        }

    /** The page is short enough to show its foot, as after the scroll that brings the line into sight. */
    @Composable
    private fun foot(
        signature: Signature,
        begun: Float = 0f,
        sheet: StatementSheet = shortPage,
    ) = statementPage(sheet, {}, Modifier.fillMaxSize().padding(EDGE.dp)) {
        signatureLine(signature, statementLook(), {}, {}, begun = begun)
    }

    private companion object {
        val shortPage = writtenPage.copy(places = writtenPage.places.takeLast(LEFT).toPersistentList())
        const val EDGE = 8
        const val LEFT = 2
        const val EMPTY = 3
        const val NOWHERE = StatementSheet.NOWHERE
        const val HALF = 0.5f
        const val NAME = "Constable Rosalind Marlowe"
        const val WHICH = "And after that? You have left the most important thing out."
        const val WHO = "Nobody signs for two people."
    }
}

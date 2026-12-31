package studio.surfaces.grounds

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.script.model.Words
import studio.script.model.words.P72Words
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.cross.EvidenceRow
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 360 by 568, letters of 2.0 and every word of the story twice: he can read the table, touch it and say his sentence. */
@Suppress("MagicNumber") // The smallest phone and the largest letters.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CaseSmallGlassTest {
    private val lexicon = Words.of("en")

    @Test
    fun heReachesEveryPaperAndHisSentence() {
        var said = 0
        val taken = mutableListOf<Int>()
        val sight = twice(CaseSample.table(papers = CaseSample.THREE))
        val hands = CaseHands(take = { paper -> taken += sight.papers.indexOfFirst { it.target == paper } }) { said++ }
        table("open", sight, hands) {
            val list = nodes().first { SemanticsActions.ScrollBy in it.config }
            assertTrue(list.boundsInRoot.height >= ROOM, "his papers have ${list.boundsInRoot.height} of $SHORT")
            val say = lexicon.text(P72Words.SAY, "name" to sight.listener.name)
            val button = nodes().single { it.clickable && it.label == say }
            assertEquals(button.size.height, button.boundsInRoot.height.toInt(), "the button is whole")
            touch(button.boundsInRoot.center)
            assertEquals(1, said, "one touch says it")
        }
    }

    /** She has a long line of her own, and the paper that she means still has its room above it. */
    @Test
    fun whatSheAnswersLeavesHisPapersTheirRoom() {
        val line = "You have shown me a tag and a list. Who saw him at the door, and when?"
        val weak = Cases.Weak.Foreign(CaseSample.papers[1].target)
        val sight = twice(CaseSample.table(CaseSample.THREE, stage = Stage.Refused(weak, "$line $line")))
        table("refused", sight, CaseHands()) {
            val list = nodes().first { SemanticsActions.ScrollBy in it.config }
            assertTrue(list.boundsInRoot.height >= ROOM, "his papers have ${list.boundsInRoot.height} of $SHORT")
        }
    }

    private fun table(
        name: String,
        sight: CaseSight,
        hands: CaseHands,
        look: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        device = ShotConfig(NARROW, SHORT),
        content = {
            val large = Density(LocalDensity.current.density, TWICE)
            CompositionLocalProvider(LocalStudioLexicon provides lexicon, LocalDensity provides large) {
                CaseTable(sight, hands, CaseSample.pictures)
            }
        },
    ) {
        advance(SETTLED)
        java.io.File("/tmp/claude-0/s/524155017255/scratchpad/d/look/case-$name.png").outputStream().use {
            drawn().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        look()
    }

    private fun twice(sight: CaseSight): CaseSight {
        val asked = "${sight.board.asked} ${sight.board.asked}"
        val papers = sight.papers.map { it.copy(row = EvidenceRow(it.key, it.target, "${it.name} ${it.name}")) }
        return sight.copy(board = sight.board.copy(asked = asked), papers = papers.toPersistentList())
    }

    private companion object {
        const val NARROW = 360
        const val SHORT = 568
        const val TWICE = 2f
        const val SETTLED = 1_000L

        /** A paper and the place under it. */
        const val ROOM = 160f
    }
}

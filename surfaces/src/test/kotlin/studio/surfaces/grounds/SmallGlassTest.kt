package studio.surfaces.grounds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.script.model.Words
import studio.script.model.words.P72Words
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What leads on or out keeps its place and the words scroll: the smallest phone, the largest letters, twice the longest words. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SmallGlassTest {
    @Test
    fun theWayOutOfTheEnvelopeStandsBeforeHisEyes() {
        var away = false
        val envelope = CaseFile.Envelope("a", DAY, null, "$SENTENCE $SENTENCE")
        small({ OpenedEnvelope("$ASK $ASK", envelope) { away = true } }) {
            val out = nodes().first { it.label == AWAY }
            assertTrue(out.isWhole(), "${out.boundsInRoot}")
            touch(listOf(out.boundsInRoot.center))
            assertTrue(away)
        }
    }

    /** The question is what he answers, and nobody is the one who is always there. */
    @Test
    fun aLongQuestionAtNightLeavesTheLastWayOutOnTheGlass() {
        val said = mutableListOf<Int>()
        val names = List(NINE) { "The porter of house number $it" } + NOBODY
        val choices = names.mapIndexed { index, name -> NightChoice(index, name, null) }.toPersistentList()
        small({ Nightly("$ASK $ASK", choices, CaseSample.pictures, { DARK }, said::add) }) {
            val nobody = nodes().first { it.description == NOBODY }
            assertTrue(nobody.isWhole(), "${nobody.boundsInRoot}")
            touch(listOf(nobody.boundsInRoot.center))
            assertEquals(listOf(NINE), said)
        }
    }

    /** Whatever he changes on the table gives him his button back, so a paper stays in reach while the listener talks. */
    @Test
    fun aLongRefusalLeavesAPaperOnTheGlass() {
        val strange = Cases.Weak.Foreign(CaseSample.papers.first().target)
        val table = CaseSample.table(CaseSample.THREE, stage = Stage.Refused(strange, "$SENTENCE $SENTENCE"))
        small({ CaseTable(table, CaseHands(), CaseSample.pictures) }) {
            val line = nodes().first { SENTENCE in it.description }
            assertTrue(line.boundsInRoot.height <= SHORT / TWICE, "${line.boundsInRoot}")
            val names = CaseSample.papers.take(CaseSample.THREE).map { it.name }
            val seen = nodes().filter { node -> node.clickable && names.any { it in node.label } && node.isWhole() }
            assertTrue(seen.isNotEmpty(), "no paper is before his eyes")
        }
    }

    private fun SemanticsNode.isWhole() = boundsInRoot.height >= size.height && boundsInRoot.height >= FINGER

    private fun small(
        content: @Composable () -> Unit,
        look: SpokenScreen.() -> Unit,
    ) = spokenScreen(device = ShotConfig(NARROW, SHORT), content = {
        val large = Density(LocalDensity.current.density, TWICE)
        CompositionLocalProvider(LocalDensity provides large, LocalStudioLexicon provides lexicon, content = content)
    }) { look() }

    private companion object {
        val lexicon = Words.of("en")
        val AWAY = lexicon.text(P72Words.AWAY)
        const val ASK = "Who had the second key on the evening before the lamp went out?"
        const val SENTENCE = "Tarn had the second key, and he put it back under the lamp before anyone came down."
        const val NOBODY = "Nobody yet"
        const val DAY = 4
        const val NINE = 9
        const val DARK = 1f
        const val TWICE = 2f
        const val FINGER = 48f
        const val NARROW = 360
        const val SHORT = 568
    }
}

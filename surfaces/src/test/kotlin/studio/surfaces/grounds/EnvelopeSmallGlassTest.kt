package studio.surfaces.grounds

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.Density
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.script.model.Words
import studio.script.model.words.P72Words
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 360 by 568, letters of 2.0 and every word twice: he reads his whole sentence and can put it away again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Pixels of the small glass.
internal class EnvelopeSmallGlassTest {
    @Test
    fun heReadsHisSentenceAndPutsItAway() {
        var away = 0
        val lexicon = Words.of("en")
        val said = "Tarn had the second key, and he put it back before anyone came. ".repeat(2).trim()
        val envelope = CaseFile.Envelope("a", DAY, null, said)
        spokenScreen(
            device = ShotConfig(NARROW, SHORT),
            content = {
                val large = Density(LocalDensity.current.density, TWICE)
                CompositionLocalProvider(LocalStudioLexicon provides lexicon, LocalDensity provides large) {
                    OpenedEnvelope("Who had the second key? ".repeat(2).trim(), envelope) { away++ }
                }
            },
        ) {
            val page = nodes().first { SemanticsActions.ScrollBy in it.config }
            assertEquals(SHORT, page.size.height, "the whole glass moves")
            val put = { nodes().single { it.clickable && it.label == lexicon.text(P72Words.AWAY) } }
            val left = put().run { positionInRoot.y + size.height - SHORT }
            assertEquals(true, page.config[SemanticsActions.ScrollBy].action?.invoke(0f, left.coerceAtLeast(0f) + EDGE))
            advance(SETTLED)
            assertTrue(
                put().boundsInRoot.height.toInt() == put().size.height,
                "the button is whole: ${put().boundsInRoot}",
            )
            touch(put().boundsInRoot.center)
            assertEquals(1, away, "one touch puts it away")
        }
    }

    private companion object {
        const val DAY = 4
        const val NARROW = 360
        const val SHORT = 568
        const val TWICE = 2f
        const val EDGE = 40f
        const val SETTLED = 1_000L
    }
}

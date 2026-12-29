package studio.apps.casefile

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.casefile.caseFile
import studio.engine.query.CaseFile
import studio.engine.query.Selectors
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.script.model.words.P72Words
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The app in a running evening. Its days are the sample's, so there is something to scroll through. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CaseFilePluginTest {
    @Test
    fun whatHeFindsWhileThePageIsOpenComesIn() =
        page { season ->
            val newest = EveningSample.date(EveningSample.LAST).format()
            assertFalse(newest in texts())
            season.finish()
            assertTrue(newest in texts(), "${texts()}")
        }

    @Test
    fun everyFaceHasItsOwnPlace() =
        page {
            scrollTo(DOWN)
            val all = place()
            press(P72Words.WITH)
            assertNotEquals(all, place())
            scrollTo(LOW)
            val his = place()
            assertEquals(TWO, listOf(all, his).filter { it > TOP }.distinct().size, "$all $his")
            press(P72Words.EVERYONE)
            assertEquals(all, place())
            press(P72Words.WITH)
            assertEquals(his, place())
        }

    @Test
    fun todayIsTheDayOfThisPhone() {
        val today = lexicon.text(P72Words.TODAY)
        page { assertFalse(today in texts(), "the days of the sample are long over") }
        page({ caseFile(it) }) { season ->
            season.finish()
            assertTrue(today in texts(), texts())
        }
    }

    private fun page(
        read: suspend TitleSession.(SessionState) -> CaseFile = {
            EveningSample.file(days = if (it.committedInputs == EveningSample.NONE) FEW else EveningSample.LAST)
        },
        play: Screen.(PlayedSeason) -> Unit,
    ) = PlayedSeason(whole = false).use { season ->
        val plugin =
            CaseFilePlugin(season.session, season.title, EveningSample.pictures) { season.session.read(it) }
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme(
                    dark = true,
                    reduceMotion = true,
                ) { plugin.Screen(AppRoute(AppId(plugin.kind)), Host(season)) }
            }
            Screen(view, frames).play(season)
        }
    }

    private class Screen(
        private val view: ComposeView,
        private val frames: ViewFrames,
    ) {
        private fun nodes(): List<SemanticsNode> {
            repeat(PASSES) {
                frames.advance(SETTLE)
                view.measure(exactly(ShotConfig.PhoneSmall.widthDp), exactly(HEIGHT))
                view.layout(EveningSample.NONE, EveningSample.NONE, view.measuredWidth, view.measuredHeight)
            }
            val root = view.getChildAt(EveningSample.NONE) as RootForTest
            root.measureAndLayoutForTest()
            return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
        }

        fun texts(): String = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString()

        private fun days() = nodes().single { SemanticsActions.ScrollToIndex in it.config }.config

        fun scrollTo(row: Int) = assertTrue(days()[SemanticsActions.ScrollToIndex].action?.invoke(row) == true)

        fun place(): Float = days()[SemanticsProperties.VerticalScrollAxisRange].value()

        fun press(word: String) {
            val label = lexicon.text(word, "name" to "Olm")
            val face =
                nodes().single { node ->
                    label in node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() &&
                        SemanticsActions.OnClick in node.config
                }
            assertTrue(face.config[SemanticsActions.OnClick].action?.invoke() == true)
        }

        private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    }

    private class Host(
        season: PlayedSeason,
    ) : PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, Unit>,
        PhoneNavigator<AppRoute, SurfaceRequest> {
        override val session = season.session.selectors
        override val title = season.title
        override val lex = lexicon
        override val nav = this
        override val services = Unit

        override fun intent(intent: Intent): Unit = error("Nothing in here is an answer")

        override fun cue(id: String) = Unit

        override fun open(
            app: AppId,
            route: AppRoute,
        ): Unit = error("He stays")

        override fun push(route: AppRoute): Unit = error("He stays")

        override fun back(): Unit = error("He stays")

        override fun home(): Unit = error("He stays")

        override fun showSurface(request: SurfaceRequest): Unit = error("He stays")
    }

    private companion object {
        val lexicon = Words.of("en")
        const val FEW = 9
        const val DOWN = 5
        const val LOW = 2
        const val PASSES = 2
        const val SETTLE = 64L
        const val TOP = 0f
        const val TWO = 2

        /** Low enough that the days below fill it. */
        const val HEIGHT = 320
    }
}

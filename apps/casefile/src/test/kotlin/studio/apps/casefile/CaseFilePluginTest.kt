package studio.apps.casefile

import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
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
import studio.script.model.LexKeys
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
import studio.ui.testkit.audit.readAloud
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

    @Test
    fun whatIsOwedStaysWhileHeReadsAndIsReadAgainWhenHeComesBack() =
        page({ EveningSample.file(open = if (it.committedInputs == EveningSample.NONE) TWO else EveningSample.ONE) }) {
            val owed = EveningSample.file().open[EveningSample.ONE].words
            assertTrue(owed in texts())
            it.finish()
            assertTrue(owed in texts(), "nothing moves under his eyes")
            open.value = false
            assertFalse(owed in texts())
            open.value = true
            assertFalse(owed in texts())
        }

    @Test
    fun aLineOpensItsPageAndThePageLeadsToWhereThePaperCameFrom() {
        val papers = PagesSample.exhibits.map { it.copy(app = AppId("files")) }.toPersistentList()
        page({ PagesSample.file.copy(exhibits = papers, open = persistentListOf()) }) {
            val sheet = papers[EveningSample.ONE]
            assertEquals(emptyList(), unheard())
            touch(sheet.title)
            assertTrue(sheet.words in texts(), texts())
            assertEquals(emptyList(), unheard())
            touch(lexicon.text(P72Words.ORIGIN))
            assertEquals(listOf(AppRoute(AppId("files"))), ways)
            back()
            assertFalse(sheet.words in texts())
            assertTrue(lexicon.text(P72Words.TITLE) in texts())
        }
    }

    /** What held, and the search: the two pages that lead further. */
    @Test
    fun thePhonesReaderFindsEveryLineOfAPage() =
        page({ PagesSample.file.copy(open = persistentListOf()) }) {
            touch(PagesSample.exhibits[EveningSample.ONE].title)
            touch(PagesSample.fact.answer.said)
            assertTrue(aloud().any { PagesSample.fact.answer.asked in it }, "${aloud()}")
            assertEquals(emptyList(), unheard())
            repeat(TWO) { back() }
            press(LexKeys.SEARCH_LABEL)
            assertTrue(aloud().any { PagesSample.exhibits.last().title in it }, "${aloud()}")
            assertEquals(emptyList(), unheard())
        }

    /** They only talked on that day. Its sheet is empty, so nothing asks him to open it. */
    @Test
    fun aDayWithoutAnEntryHasNothingToOpen() {
        val quiet = EveningSample.file().days.map { it.copy(moments = persistentListOf()) }
        page({ CaseFile(days = quiet.toPersistentList()) }) {
            assertTrue(quiet.last().date.format() in texts(), texts())
            assertEquals(emptySet(), offers() intersect listOf(P72Words.OPEN, P72Words.FOLD).map { lexicon.text(it) })
        }
    }

    /** The marks of a day are drawn, so whoever hears the page needs a word for each. */
    @Test
    fun everyMarkIsHeard() =
        page {
            val kinds =
                listOf(P72Words.OPENED, P72Words.FOUND, P72Words.DECIDED, P72Words.PROVED, P72Words.SEALED)
                    .map { word -> lexicon.text(word) }
            assertEquals(kinds, heard().filter { word -> word in kinds }.take(kinds.size))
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
        val open = mutableStateOf(true)
        val host = Host(season)
        frames.mount { view ->
            view.setContent {
                StudioTheme(
                    dark = true,
                    reduceMotion = true,
                ) { if (open.value) plugin.Screen(AppRoute(AppId(plugin.kind)), host) }
            }
            Screen(view, frames, open, host.ways).play(season)
        }
    }

    private class Screen(
        private val view: ComposeView,
        private val frames: ViewFrames,
        val open: MutableState<Boolean>,
        val ways: List<AppRoute>,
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

        /** What a touch would do, as the reader says it. */
        fun offers() = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.label }.toSet()

        fun heard() = nodes().flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

        /** What the phone's own reader finds. */
        fun aloud(): List<String> = nodes().let { view.readAloud() }

        /** What stands on the page and no blind player ever hears of. */
        fun unheard(): List<String> {
            val found = aloud().toSet()
            val seen = merged().filterNot { it.boundsInRoot.isEmpty }.map { it.words() }
            return seen.filter(String::isNotEmpty) - found
        }

        private fun merged(): List<SemanticsNode> {
            nodes()
            val root = view.getChildAt(EveningSample.NONE) as RootForTest
            return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        }

        private fun SemanticsNode.words() =
            config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
                ?: config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .joinToString { it.text }

        /** The one thing on the page that says [words] and can be touched. */
        fun touch(words: String) {
            val line =
                merged().single { node ->
                    SemanticsActions.OnClick in node.config &&
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            .orEmpty()
                            .any { it.text == words }
                }
            assertTrue(line.config[SemanticsActions.OnClick].action?.invoke() == true)
        }

        fun back() = (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()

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
        val ways = mutableListOf<AppRoute>()

        override fun intent(intent: Intent): Unit = error("Nothing in here is an answer")

        override fun cue(id: String) = Unit

        override fun open(
            app: AppId,
            route: AppRoute,
        ): Unit = error("He stays")

        override fun push(route: AppRoute) {
            ways.add(route)
        }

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

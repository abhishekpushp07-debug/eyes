package studio.apps.files

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArchiveLinkTest {
    private val frames = ViewFrames()
    private val app = AppDef(AppId("archive"), "files", "A")
    private val focus = OpContext.InApp(app.id)
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
    private val date = StoryDate(YEAR, ONE, ONE)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val player = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
    private val sender = Contact(ContactId("host"), "Host")
    private val old = ThreadDef(ThreadId("old"), "A", ThreadKind.ARCHIVE, "A", AppId("chat"))
    private val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("B")))
    private val pack = EpisodePack(header, listOf(Op.Ask(ZERO), Op.Lock("", true)), listOf(ask))
    private val base =
        FileDef(AssetId("old"), FileDetails("box", "Box", date), FileContent.OldChat(old.id), FileVisibility.Always)
    private val entries =
        List(ROWS) { index ->
            val time = StoryInstant(date, StoryClock(index))
            SeedEntry((index - ROWS).toLong(), old.id, time, sender.id, "Entry $index")
        }

    @Test
    fun theFilesDestinationStartsAtTheExactLateMessageAndExpiresItsLink() {
        val title = title(listOf(base))
        title.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(focus))
            run.advanceUntilIdle()
            val page = checkNotNull(FilesPage.open(session, title))
            assertEquals(ROWS, page.archive(LAST)?.line)
            assertNull(page.archive(ZERO.toLong()))
            assertNull(page.archive(Long.MIN_VALUE))
            assertNull(page.archive(LAST - ROWS))
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            val host = title.filesHost(session)
            val route = AppRoute(app.id, at = LAST)
            frames.mount { view ->
                view.setContent { StudioTheme(dark = false) { plugin.Screen(route, host) } }
                val text = view.labels()
                assertTrue(entries.last().text in text)
                assertTrue(entries.first().text !in text)
            }
            session.intent(Intent.Focus(null))
            run.advanceUntilIdle()
            assertNull(page.archive(LAST))
            host.close()
        }
    }

    /** A restart brings the save and an app that knows nothing. What the save keeps is read in OldChatPlaceTest. */
    @Test
    fun aBookOpensWhereItWasLeftForAnAppThatKnowsOnlyTheSave() {
        val title = title(listOf(base))
        title.playing(pack).use { run ->
            run.director.intent(Intent.Focus(focus))
            run.advanceUntilIdle()
            val host = title.filesHost(run.director)

            fun page(read: ComposeView.() -> Unit): List<String> {
                val plugin = filesApp(run.director, title, pack, EmptyCoroutineContext)
                var page = emptyList<String>()
                frames.mount { view ->
                    view.setContent { StudioTheme(dark = false) { plugin.Screen(AppRoute(app.id), host) } }
                    view.act(base.details.name, SemanticsActions.OnClick) { it() }
                    view.read()
                    page = view.labels().filter { it.startsWith("Entry") }
                }
                run.advanceUntilIdle()
                return page
            }
            assertEquals(entries.first().text, page {}.first())
            val left = page { act(entries.first().text, SemanticsActions.ScrollBy) { it(ZERO.toFloat(), DISTANCE) } }
            assertTrue(entries.first().text !in left && entries.last().text !in left, "$left")
            assertEquals(left, page {})
            host.close()
        }
    }

    @Test
    fun theSameSeedCannotOpenALockedOrAmbiguousOldChat() {
        val locked = base.copy(visibleFrom = FileVisibility.Granted(PinId("later"), header.season))
        val duplicate = base.copy(id = AssetId("other"))
        for (catalog in listOf(listOf(locked), listOf(base, duplicate))) {
            val title = title(catalog)
            title.playing(pack).use { run ->
                val session = run.director
                session.intent(Intent.Focus(focus))
                run.advanceUntilIdle()
                val page = checkNotNull(FilesPage.open(session, title))
                assertNull(page.archive(LAST))
            }
        }
    }

    private fun title(files: List<FileDef>) =
        TitlePack(
            manifest,
            Cast(listOf(player, sender), listOf(old)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds = SeedHistory(entries),
            files = FileDirectory(listOf(FileFolder("box", "Box")), files),
        )

    /** On the thing with this [label] or on the first one around it that can do this. */
    private fun <T : Function<Boolean>> ComposeView.act(
        label: String,
        key: SemanticsPropertyKey<AccessibilityAction<T>>,
        invoke: (T) -> Boolean,
    ) {
        val named = nodes().filter { node -> node.words().any { it == label } }
        val able =
            named.firstNotNullOf { node ->
                generateSequence(node) { it.parent }.firstOrNull { key in it.config }
            }
        assertTrue(invoke(checkNotNull(able.config[key].action)))
        repeat(FRAMES) { nodes() }
    }

    private fun ComposeView.labels(): List<String> = nodes().flatMap { it.words() }

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(ZERO) as RootForTest)
            .semanticsOwner
            .getAllSemanticsNodes(true)
    }

    private companion object {
        const val YEAR = 2024
        const val ZERO = 0
        const val ONE = 1
        const val LAST = -1L
        const val ROWS = 32
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 8
        const val FRAME_MS = 32L
        const val DISTANCE = 700f
    }
}
